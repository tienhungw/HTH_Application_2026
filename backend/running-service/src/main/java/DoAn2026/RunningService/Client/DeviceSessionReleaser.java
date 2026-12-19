package DoAn2026.RunningService.Client;

import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Trả thiết bị (phiên sử dụng ở Device Service) khi buổi chạy kết thúc theo mọi cách: FINISHED (tay, tự tới đích,
 * AUTO_ABANDONED, ACCOUNT_DELETED) và DISCARDED. Gọi sau khi commit, chạy nền, thử lại với thời gian chờ tăng gấp đôi
 * (app.running.device-release-*). Hết lượt thử vẫn lỗi thì Device Service tự trả sau app.device.session-max-idle.
 */
@Slf4j
@Component
public class DeviceSessionReleaser {

    private final DeviceClient deviceClient;
    private final RunningProperties properties;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "device-release");
        thread.setDaemon(true);
        return thread;
    });

    public DeviceSessionReleaser(DeviceClient deviceClient, RunningProperties properties) {
        this.deviceClient = deviceClient;
        this.properties = properties;
    }

    public void releaseAfterCommit(String deviceId, String runId) {
        if (deviceId == null || runId == null) {
            return;
        }
        TransactionUtils.runAfterCommit(() -> scheduler.execute(() -> attempt(deviceId, runId, 1)));
    }

    // Không chờ commit (ví dụ lưu buổi chạy thất bại sau khi đã giữ thiết bị)
    public void releaseNow(String deviceId, String runId) {
        scheduler.execute(() -> attempt(deviceId, runId, 1));
    }

    void attempt(String deviceId, String runId, int attempt) {
        try {
            deviceClient.releaseSession(deviceId, runId);
            log.debug("Device {} released after run {}", deviceId, runId);
        } catch (Exception e) {
            if (attempt >= properties.getDeviceReleaseMaxAttempts()) {
                log.warn("Giving up releasing device {} after run {} ({} attempts): {}. Device Service will release it "
                        + "after the idle timeout", deviceId, runId, attempt, e.getMessage());
                return;
            }
            Duration delay = properties.getDeviceReleaseInitialBackoff().multipliedBy(1L << (attempt - 1));
            log.info("Releasing device {} after run {} failed (attempt {}), retrying in {}: {}", deviceId, runId,
                    attempt, delay, e.getMessage());
            scheduler.schedule(() -> attempt(deviceId, runId, attempt + 1), delay.toMillis(), TimeUnit.MILLISECONDS);
        }
    }

    @PreDestroy
    void shutdown() {
        scheduler.shutdown();
    }
}
