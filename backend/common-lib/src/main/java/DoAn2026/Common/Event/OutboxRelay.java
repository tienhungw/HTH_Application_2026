package DoAn2026.Common.Event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Gửi event trong outbox_events lên Kafka, chỉ xóa dòng khi Kafka đã xác nhận. Được đánh thức ngay sau mỗi commit;
 * quét định kỳ để gửi lại event còn sót (Kafka lỗi, service bị tắt ngay sau commit).
 * Giao "ít nhất một lần": sập giữa lúc gửi và lúc xóa thì event gửi lại với eventId cũ, consumer bỏ qua nhờ
 * processed_events.
 * Dùng một thread riêng: lúc Kafka lỗi việc chờ gửi có thể lâu, không được chiếm pool của @Scheduled (hạn bấm SOS).
 */
@Slf4j
@RequiredArgsConstructor
public class OutboxRelay implements EventOutbox, SmartLifecycle {

    private static final int BATCH_SIZE = 50;
    private static final Duration POLL_INTERVAL = Duration.ofSeconds(5);
    private static final Duration MAX_RETRY_DELAY = Duration.ofMinutes(1);
    // Dài hơn delivery.timeout.ms mặc định (120s): producer luôn tự kết luận thành công hay thất bại trước
    private static final Duration SEND_TIMEOUT = Duration.ofSeconds(150);

    private final OutboxStore store;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final TransactionTemplate transaction;
    private final ObjectMapper objectMapper;

    private final AtomicBoolean wakeUpQueued = new AtomicBoolean();
    private volatile ScheduledExecutorService executor;

    @Override
    public void save(String topic, String key, EventEnvelope<Object> envelope) {
        try {
            store.insert(envelope.getEventId(), topic, key, objectMapper.writeValueAsString(envelope));
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize event for topic " + topic, e);
        }
    }

    @Override
    public void wakeUp() {
        ScheduledExecutorService current = executor;
        // Nhiều event commit cùng lúc chỉ cần một lượt gửi
        if (current == null || !wakeUpQueued.compareAndSet(false, true)) {
            return;
        }
        try {
            current.execute(() -> {
                // Hạ cờ TRƯỚC khi đọc bảng: event commit trong lúc đang đọc sẽ xếp thêm một lượt nữa
                wakeUpQueued.set(false);
                drain();
            });
        } catch (RejectedExecutionException e) {
            // Service đang tắt: event vẫn nằm trong database, lần khởi động sau gửi tiếp
            wakeUpQueued.set(false);
        }
    }

    /** Gửi tới khi hết event tới hạn hoặc gặp lỗi. Không ném lỗi, nếu không lịch quét định kỳ sẽ dừng hẳn. */
    void drain() {
        try {
            boolean more = true;
            while (more && !Thread.currentThread().isInterrupted()) {
                more = Boolean.TRUE.equals(transaction.execute(status -> sendBatch()));
            }
        } catch (Exception e) {
            log.error("Outbox relay failed, will retry in {}s", POLL_INTERVAL.toSeconds(), e);
        }
    }

    // true: có thể còn event, đọc tiếp lô sau
    private boolean sendBatch() {
        if (!store.tryLock()) {
            return false;
        }
        List<OutboxMessage> batch = store.findDue(BATCH_SIZE);
        for (OutboxMessage message : batch) {
            try {
                // Gửi dạng cây JSON để serializer của KafkaTemplate ghi ra đúng nội dung đã lưu
                JsonNode envelope = objectMapper.readTree(message.getEnvelope());
                kafkaTemplate.send(EventPublisher.record(message.getTopic(), message.getKey(), message.getEventId(),
                                envelope.path("sourceService").asText(), envelope))
                        .get(SEND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            } catch (Exception e) {
                Duration delay = retryDelay(message.getAttempts());
                log.warn("Failed to send outbox event {} to topic {} (attempt {}), retrying in {}s",
                        message.getEventId(), message.getTopic(), message.getAttempts() + 1, delay.toSeconds(), e);
                store.retryLater(message.getId(), delay);
                // Thường là Kafka đang lỗi: dừng lô, không chờ hết hạn từng event
                return false;
            }
            store.delete(message.getId());
        }
        return batch.size() == BATCH_SIZE;
    }

    static Duration retryDelay(int attempts) {
        Duration delay = POLL_INTERVAL.multipliedBy(1L << Math.min(attempts, 10));
        return delay.compareTo(MAX_RETRY_DELAY) > 0 ? MAX_RETRY_DELAY : delay;
    }

    @Override
    public synchronized void start() {
        if (executor != null) {
            return;
        }
        ScheduledExecutorService created = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "outbox-relay");
            thread.setDaemon(true);
            return thread;
        });
        created.scheduleWithFixedDelay(this::drain, 0, POLL_INTERVAL.toMillis(), TimeUnit.MILLISECONDS);
        executor = created;
    }

    @Override
    public synchronized void stop() {
        ScheduledExecutorService current = executor;
        if (current == null) {
            return;
        }
        executor = null;
        current.shutdown();
        try {
            if (!current.awaitTermination(5, TimeUnit.SECONDS)) {
                current.shutdownNow();
            }
        } catch (InterruptedException e) {
            current.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return executor != null;
    }
}
