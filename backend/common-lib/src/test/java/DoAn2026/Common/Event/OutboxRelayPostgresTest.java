package DoAn2026.Common.Event;

import DoAn2026.Common.Configuration.CommonOutboxAutoConfiguration;
import DoAn2026.Common.Configuration.VietnamTimeModule;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.serializer.JsonSerializer;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Outbox chạy trên PostgreSQL thật với đúng file migration của service; chỉ Kafka là giả lập. */
class OutboxRelayPostgresTest {

    private static final Path AUTH = Path.of("../auth-service/src/main/resources/db/migration/V5__outbox_events.sql");
    private static final List<Path> OTHERS = List.of(
            Path.of("../user-service/src/main/resources/db/migration/V6__outbox_events.sql"),
            Path.of("../social-service/src/main/resources/db/migration/V4__outbox_events.sql"),
            Path.of("../club-service/src/main/resources/db/migration/V8__outbox_events.sql"),
            Path.of("../running-service/src/main/resources/db/migration/V6__outbox_events.sql"));

    private static EmbeddedPostgres postgres;
    private static JdbcTemplate jdbc;
    private static TransactionTemplate transaction;

    private final ObjectMapper mapper = new ObjectMapper().registerModule(new VietnamTimeModule());
    private final List<ProducerRecord<String, Object>> sent = new CopyOnWriteArrayList<>();
    private volatile Predicate<ProducerRecord<String, Object>> broken = record -> false;
    private KafkaTemplate<String, Object> kafka;
    private OutboxRelay relay;
    private EventPublisher publisher;

    @BeforeAll
    static void startDatabase() throws Exception {
        postgres = EmbeddedPostgres.start();
        DataSource dataSource = postgres.getPostgresDatabase();
        jdbc = new JdbcTemplate(dataSource);
        transaction = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        jdbc.execute(Files.readString(AUTH));
    }

    @AfterAll
    static void stopDatabase() throws Exception {
        postgres.close();
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        jdbc.execute("TRUNCATE outbox_events");
        kafka = mock(KafkaTemplate.class);
        when(kafka.send(any(ProducerRecord.class))).thenAnswer(call -> {
            ProducerRecord<String, Object> record = call.getArgument(0);
            if (broken.test(record)) {
                return CompletableFuture.failedFuture(new IllegalStateException("Kafka down"));
            }
            sent.add(record);
            return CompletableFuture.completedFuture(null);
        });
        relay = newRelay();
        publisher = new EventPublisher(kafka, "auth-service", relay);
    }

    @AfterEach
    void tearDown() {
        relay.stop();
    }

    @Test
    void allServicesUseTheSameTable() throws Exception {
        for (Path migration : OTHERS) {
            // Service chưa được đưa vào repo thì bỏ qua; đã có thư mục mà thiếu migration thì test vẫn báo lỗi
            if (!Files.isDirectory(migration.subpath(0, 2))) {
                continue;
            }
            assertThat(Files.readString(migration)).as(migration.toString()).isEqualTo(Files.readString(AUTH));
        }
    }

    @Test
    void sendsRightAfterCommitAndRemovesRow() {
        relay.start();
        await(() -> relay.isRunning());
        transaction.executeWithoutResult(status -> {
            publisher.publishAfterCommit("run.completed", "u1", Map.of("n", 1));
            assertThat(pending()).isEqualTo(1);
            assertThat(sent).isEmpty();
        });
        // Ngắn hơn chu kỳ quét 5 giây: chứng tỏ được đánh thức ngay sau commit
        await(Duration.ofSeconds(3), () -> sent.size() == 1 && pending() == 0);
    }

    @Test
    void rollbackLeavesNothingToSend() {
        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            publisher.publishAfterCommit("run.completed", "u1", Map.of("n", 1));
            throw new IllegalStateException("rollback");
        })).hasMessage("rollback");
        relay.drain();
        assertThat(pending()).isZero();
        assertThat(sent).isEmpty();
    }

    @Test
    void publishOutsideTransactionIsAlsoStored() {
        publisher.publishAfterCommit("run.completed", "u1", Map.of("n", 1));
        assertThat(pending()).isEqualTo(1);
        relay.drain();
        assertThat(numbers()).containsExactly(1);
    }

    @Test
    void keepsEventWhenKafkaFailsAndSendsItAfterRecovery() {
        broken = record -> true;
        publish("u1", 1);
        relay.drain();
        assertThat(pending()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT attempts FROM outbox_events", Integer.class)).isEqualTo(1);
        // Chưa tới hạn thử lại thì không gửi
        broken = record -> false;
        relay.drain();
        assertThat(sent).isEmpty();

        makeDue();
        relay.drain();
        assertThat(numbers()).containsExactly(1);
        assertThat(pending()).isZero();
    }

    @Test
    void laterEventOfSameKeyWaitsWhileOtherKeysContinue() {
        broken = record -> number(record) == 1;
        publish("u1", 1);
        publish("u1", 2);
        publish("u2", 3);
        relay.drain();
        relay.drain();
        assertThat(numbers()).containsExactly(3);

        broken = record -> false;
        makeDue();
        relay.drain();
        assertThat(numbers()).containsExactly(3, 1, 2);
    }

    @Test
    void eventLeftByStoppedServiceIsSentAfterRestart() {
        // Relay chưa chạy = service bị tắt ngay sau commit
        publish("u1", 1);
        assertThat(pending()).isEqualTo(1);
        OutboxRelay restarted = newRelay();
        restarted.start();
        try {
            await(() -> sent.size() == 1 && pending() == 0);
        } finally {
            restarted.stop();
        }
    }

    @Test
    void sameJsonAndHeadersAsDirectPublish() throws Exception {
        Map<String, Object> payload = Map.of("ten", "Nguyễn Văn Á", "distance", 5012.375, "big", 9_007_199_254_740_993L,
                "at", LocalDateTime.of(2026, 12, 16, 8, 30), "list", List.of(1, 2));
        new EventPublisher(kafka, "auth-service").publishAfterCommit("run.completed", "u1", payload);
        publisher.publishAfterCommit("run.completed", "u1", payload);
        relay.drain();

        assertThat(sent).hasSize(2);
        JsonNode direct = json(sent.get(0));
        JsonNode outbox = json(sent.get(1));
        assertThat(outbox.get("payload")).isEqualTo(direct.get("payload"));
        assertThat(outbox.fieldNames()).toIterable().containsExactlyElementsOf(() -> direct.fieldNames());
        assertThat(outbox.get("sourceService").asText()).isEqualTo("auth-service");
        assertThat(sent.get(1).key()).isEqualTo("u1");
        assertThat(sent.get(1).headers().lastHeader("eventId").value())
                .asString().isEqualTo(outbox.get("eventId").asText());
        assertThat(sent.get(1).headers().toArray()).hasSameSizeAs(sent.get(0).headers().toArray());
    }

    @Test
    void concurrentPublishersLoseNothingAndKeepOrderPerKey() throws Exception {
        relay.start();
        ExecutorService pool = Executors.newFixedThreadPool(6);
        List<Future<?>> tasks = new ArrayList<>();
        for (int t = 0; t < 6; t++) {
            String key = "u" + t;
            tasks.add(pool.submit(() -> {
                for (int n = 0; n < 40; n++) {
                    publish(key, n);
                }
            }));
        }
        for (Future<?> task : tasks) {
            task.get();
        }
        pool.shutdown();
        await(() -> pending() == 0);
        assertThat(sent).hasSize(240);
        for (int t = 0; t < 6; t++) {
            String key = "u" + t;
            assertThat(sent.stream().filter(r -> r.key().equals(key)).map(this::number).toList()).isSorted();
        }
    }

    @Test
    void retryDelayGrowsUpToOneMinute() {
        assertThat(OutboxRelay.retryDelay(0)).isEqualTo(Duration.ofSeconds(5));
        assertThat(OutboxRelay.retryDelay(2)).isEqualTo(Duration.ofSeconds(20));
        assertThat(OutboxRelay.retryDelay(1000)).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void relayBeanExistsOnlyWhenEnabled() {
        ApplicationContextRunner context = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(CommonOutboxAutoConfiguration.class))
                .withBean(JdbcTemplate.class, () -> jdbc)
                .withBean(KafkaTemplate.class, () -> kafka)
                .withBean(PlatformTransactionManager.class, () -> transaction.getTransactionManager())
                .withBean(ObjectMapper.class, () -> mapper);
        context.run(c -> assertThat(c).doesNotHaveBean(EventOutbox.class));
        context.withPropertyValues("app.outbox.enabled=false").run(c -> assertThat(c).doesNotHaveBean(EventOutbox.class));
        context.withPropertyValues("app.outbox.enabled=true").run(c -> assertThat(c).hasSingleBean(EventOutbox.class));
    }

    private OutboxRelay newRelay() {
        return new OutboxRelay(new OutboxStore(jdbc), kafka, transaction, mapper);
    }

    private void publish(String key, int n) {
        transaction.executeWithoutResult(status -> publisher.publishAfterCommit("run.completed", key, Map.of("n", n)));
    }

    private static int pending() {
        return jdbc.queryForObject("SELECT count(*) FROM outbox_events", Integer.class);
    }

    private static void makeDue() {
        jdbc.update("UPDATE outbox_events SET next_attempt_at = now()");
    }

    private List<Integer> numbers() {
        return sent.stream().map(this::number).toList();
    }

    private int number(ProducerRecord<String, Object> record) {
        return ((JsonNode) record.value()).at("/payload/n").asInt();
    }

    private JsonNode json(ProducerRecord<String, Object> record) throws Exception {
        try (JsonSerializer<Object> serializer = new JsonSerializer<>(mapper)) {
            return mapper.readTree(serializer.serialize(record.topic(), record.value()));
        }
    }

    private static void await(BooleanSupplier condition) {
        await(Duration.ofSeconds(20), condition);
    }

    private static void await(Duration limit, BooleanSupplier condition) {
        long end = System.nanoTime() + limit.toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("timed out").isLessThan(end);
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
