package DoAn2026.DeviceService.Job;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Service.ConnectionStateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chuyển OFFLINE các thiết bị quá offline-timeout không gửi bản tin nào, cho trường hợp Last Will
 * không tới (broker khởi động lại, mạng chập chờn).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OfflineSweepJob {

    // Giới hạn mỗi lượt để một lần quét không giữ thread quá lâu; phần còn lại xử lý ở lượt sau (5 giây)
    private static final int MAX_PER_SWEEP = 500;

    private final ConnectionStateService connectionState;
    private final DeviceProperties properties;

    @Scheduled(fixedDelayString = "${app.device.offline-sweep-interval}")
    public void sweep() {
        try {
            int count = connectionState.sweepStale(properties.getOfflineTimeout(), MAX_PER_SWEEP);
            if (count > 0) {
                log.info("Marked {} device(s) OFFLINE after heartbeat timeout", count);
            }
        } catch (Exception e) {
            // Redis lỗi tạm thời: lượt sau quét lại
            log.warn("Offline sweep failed: {}", e.getMessage());
        }
    }
}
