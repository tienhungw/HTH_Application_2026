package DoAn2026.DeviceService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Entity.Device;
import DoAn2026.DeviceService.Repository.DeviceRepository;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import DoAn2026.DeviceService.Service.Impl.DevicePairingManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Phòng mất đồng bộ với Running Service (lệnh trả thiết bị bị mất): phiên sử dụng giữ quá app.device.session-max-idle
 * mà không có bản tin nào từ thiết bị thì tự trả. Mỗi thiết bị một transaction, lỗi một thiết bị không chặn thiết bị khác.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeviceSessionSweepJob {

    private final DeviceRepository deviceRepository;
    private final DevicePairingManager pairingManager;
    private final ConnectionStateService connectionState;
    private final DeviceProperties properties;
    private final PlatformTransactionManager transactionManager;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.device.session-sweep-interval}")
    public void releaseIdleSessions() {
        LocalDateTime cutoff = TimeUtils.now(clock).minus(properties.getSessionMaxIdle());
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        int released = 0;
        for (String deviceId : deviceRepository.findSessionDevicesStartedBefore(cutoff)) {
            try {
                Boolean done = transaction.execute(status -> {
                    Device device = deviceRepository.findById(deviceId).orElse(null);
                    LocalDateTime lastSeen = device == null ? null : connectionState.lastSeenOf(device);
                    return pairingManager.releaseIfIdle(deviceId, lastSeen, cutoff);
                });
                if (Boolean.TRUE.equals(done)) {
                    released++;
                }
            } catch (Exception e) {
                log.warn("Cannot release idle session of device {}: {}", deviceId, e.getMessage());
            }
        }
        if (released > 0) {
            log.info("Released {} idle device session(s)", released);
        }
    }
}
