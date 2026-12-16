package DoAn2026.DeviceService.Service.Impl;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Exception.PairingLimitReachedException;
import DoAn2026.DeviceService.Repository.DeviceHistoryRepository;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.DeviceBindingCache;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ghép thiết bị và phiên sử dụng trên PostgreSQL thật (embedded, chạy đủ migration Flyway) để kiểm chứng khóa dòng
 * SELECT ... FOR UPDATE và các unique index một phần. Không cần Docker.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({DevicePairingManager.class, DeviceSupport.class, DevicePairingManagerPostgresTest.Config.class})
@TestPropertySource(properties = {"spring.flyway.enabled=true", "spring.jpa.hibernate.ddl-auto=validate"})
class DevicePairingManagerPostgresTest {

    private static final EmbeddedPostgres POSTGRES = start();

    @MockBean
    private DeviceBindingCache bindingCache;

    @Autowired
    private DevicePairingManager manager;
    @Autowired
    private DeviceRepository deviceRepository;
    @Autowired
    private DevicePairingRepository pairingRepository;
    @Autowired
    private DeviceHistoryRepository historyRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    @AfterAll
    static void stop() throws IOException {
        POSTGRES.close();
    }

    @Test
    void fiveConcurrentPairings_exactlyThreeSucceed() throws Exception {
        String deviceId = newDevice();
        int requests = 5;
        CountDownLatch ready = new CountDownLatch(requests);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(requests);
        List<Future<String>> results = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            String user = UUID.randomUUID().toString();
            results.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                // Như @Transactional(noRollbackFor = PairingLimitReachedException.class) của pairDevice: lỗi giới hạn
                // vẫn commit để lưu lịch sử (TransactionTemplate luôn rollback khi có exception nên bắt ở trong)
                return transaction().execute(status -> {
                    try {
                        manager.pair(deviceId, user);
                        return "OK";
                    } catch (PairingLimitReachedException e) {
                        return "LIMIT";
                    }
                });
            }));
        }
        ready.await(10, TimeUnit.SECONDS);
        go.countDown();
        List<String> outcomes = new ArrayList<>();
        for (Future<String> result : results) {
            outcomes.add(result.get(30, TimeUnit.SECONDS));
        }
        pool.shutdown();

        assertThat(outcomes).filteredOn("OK"::equals).hasSize(3);
        assertThat(outcomes).filteredOn("LIMIT"::equals).hasSize(2);
        assertThat(pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId)).isEqualTo(3);
        assertThat(deviceRepository.findById(deviceId).orElseThrow().getLifecycleStatus())
                .isEqualTo(DeviceLifecycleStatus.PAIRED);
        // Hai lần bị từ chối đều được ghi lịch sử kèm userId, dù trả lỗi
        assertThat(historyRepository.findByDeviceIdAndEventTypeOrderByCreatedAtDesc(deviceId,
                DeviceHistoryEventType.PAIRING_REJECTED_LIMIT, PageRequest.of(0, 10)).getContent())
                .hasSize(2)
                .allSatisfy(h -> assertThat(h.getUserId()).isNotNull());
    }

    @Test
    void unpairFreesOneSlot_andUserKeepsOneDevice() {
        String deviceId = newDevice();
        String a = UUID.randomUUID().toString();
        String b = UUID.randomUUID().toString();
        String c = UUID.randomUUID().toString();
        String d = UUID.randomUUID().toString();
        inTx(() -> manager.pair(deviceId, a));
        inTx(() -> manager.pair(deviceId, b));
        inTx(() -> manager.pair(deviceId, c));
        // Ghép lại thiết bị đang ghép: không lỗi, không thêm dòng
        inTx(() -> manager.pair(deviceId, a));
        assertThat(pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId)).isEqualTo(3);

        assertThatThrownBy(() -> inTx(() -> manager.pair(deviceId, d)))
                .isInstanceOf(PairingLimitReachedException.class);

        inTx(() -> manager.unpair(deviceId, b, PairingEndReason.USER_REQUEST, DeviceHistoryReason.USER_REQUEST,
                null, b, DeviceErrorCode.NO_DEVICE_PAIRED));
        inTx(() -> manager.pair(deviceId, d));
        assertThat(pairingRepository.countByDeviceIdAndUnpairedAtIsNull(deviceId)).isEqualTo(3);

        // Mỗi tài khoản vẫn chỉ một thiết bị
        String other = newDevice();
        assertThatThrownBy(() -> inTx(() -> manager.pair(other, a)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(DeviceErrorCode.USER_ALREADY_HAS_DEVICE);
    }

    @Test
    void session_oneUserAtATime_releaseAndUnpairEndIt() {
        String deviceId = newDevice();
        String a = UUID.randomUUID().toString();
        String b = UUID.randomUUID().toString();
        String runA = UUID.randomUUID().toString();
        String runB = UUID.randomUUID().toString();
        inTx(() -> manager.pair(deviceId, a));
        inTx(() -> manager.pair(deviceId, b));

        inTx(() -> manager.acquireSession(deviceId, a, runA));
        // Gọi lại cùng runId không lỗi
        inTx(() -> manager.acquireSession(deviceId, a, runA));
        assertThatThrownBy(() -> inTx(() -> manager.acquireSession(deviceId, b, runB)))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(DeviceErrorCode.DEVICE_IN_USE);

        // Trả nhầm runId không làm gì; trả đúng thì người khác giữ được
        assertThat(inTxResult(() -> manager.releaseSession(deviceId, runB, DeviceHistoryReason.RUN_ENDED))).isFalse();
        assertThat(inTxResult(() -> manager.releaseSession(deviceId, runA, DeviceHistoryReason.RUN_ENDED))).isTrue();
        assertThat(inTxResult(() -> manager.releaseSession(deviceId, runA, DeviceHistoryReason.RUN_ENDED))).isFalse();
        inTx(() -> manager.acquireSession(deviceId, b, runB));
        Device device = deviceRepository.findById(deviceId).orElseThrow();
        assertThat(device.getActiveUserId()).isEqualTo(b);
        assertThat(device.getLastSessionUserId()).isEqualTo(a);

        // Người đang dùng gỡ ghép thì phiên cũng kết thúc
        inTx(() -> manager.unpair(deviceId, b, PairingEndReason.USER_REQUEST, DeviceHistoryReason.USER_REQUEST,
                null, b, DeviceErrorCode.NO_DEVICE_PAIRED));
        assertThat(deviceRepository.findById(deviceId).orElseThrow().getActiveUserId()).isNull();

        // Người chưa ghép không giữ được thiết bị
        assertThatThrownBy(() -> inTx(() -> manager.acquireSession(deviceId, UUID.randomUUID().toString(), UUID.randomUUID().toString())))
                .isInstanceOf(AppException.class)
                .extracting(e -> ((AppException) e).getErrorCode())
                .isEqualTo(DeviceErrorCode.DEVICE_NOT_PAIRED);
    }

    // ------------------------------------------------------------------ helpers

    private TransactionTemplate transaction() {
        return new TransactionTemplate(transactionManager);
    }

    private void inTx(Runnable action) {
        transaction().executeWithoutResult(status -> action.run());
    }

    private <T> T inTxResult(java.util.function.Supplier<T> action) {
        return transaction().execute(status -> action.get());
    }

    private String newDevice() {
        byte[] mac = new byte[6];
        ThreadLocalRandom.current().nextBytes(mac);
        byte[] hash = new byte[64];
        ThreadLocalRandom.current().nextBytes(hash);
        Device device = deviceRepository.saveAndFlush(Device.builder()
                .deviceCode("hth-" + HexFormat.of().formatHex(mac))
                .name("Thiết bị thử")
                .model("ESP32-MAX30102-NEO-M8N")
                .deviceCodeHash(HexFormat.of().formatHex(hash))
                .lifecycleStatus(DeviceLifecycleStatus.AVAILABLE)
                .connectionStatus(DeviceConnectionStatus.OFFLINE)
                .createdBy(UUID.randomUUID().toString())
                .build());
        return device.getId();
    }

    private static EmbeddedPostgres start() {
        try {
            return EmbeddedPostgres.start();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @TestConfiguration
    static class Config {

        @Bean
        DataSource dataSource() {
            return POSTGRES.getPostgresDatabase();
        }

        @Bean
        DeviceProperties deviceProperties() {
            DeviceProperties properties = new DeviceProperties();
            properties.setMaxPairingsPerDevice(3);
            return properties;
        }

        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }
}
