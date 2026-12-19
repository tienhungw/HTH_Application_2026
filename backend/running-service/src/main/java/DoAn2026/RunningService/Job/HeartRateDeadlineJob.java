package DoAn2026.RunningService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Utils.Ids;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Repository.HeartRateAlertRepository;
import DoAn2026.RunningService.Service.RunSafetyService;
import DoAn2026.RunningService.Service.HeartRateStateStore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Kiểm tra hạn bấm "Tắt" bằng job thay vì chờ bản tin tiếp theo: thiết bị có thể ngừng gửi dữ liệu đúng lúc
 * người chạy gặp sự cố, khi đó vẫn phải tính bỏ lỡ và gửi SOS.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HeartRateDeadlineJob {

    private final HeartRateStateStore stateStore;
    private final HeartRateAlertRepository alertRepository;
    private final RunSafetyService safetyService;
    private final RunningProperties properties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.running.heart-rate.deadline-sweep-interval:PT1S}")
    public void sweep() {
        long due = TimeUtils.toEpochMilli(TimeUtils.now(clock).minus(properties.getHeartRate().getAckGrace()));
        Set<String> runIds = stateStore.dueDeadlines(due);
        for (String runId : runIds) {
            // ZREM trước: hai tiến trình cùng quét thì chỉ bên xóa được mới xử lý
            if (stateStore.removeDeadline(Ids.normalize(runId))) {
                handle(Ids.normalize(runId));
            }
        }
    }

    // Dự phòng khi mất sorted set trong Redis: cảnh báo còn mở trong database đã quá hạn
    @Scheduled(fixedDelayString = "PT30S", initialDelayString = "PT30S")
    public void sweepDatabase() {
        LocalDateTime cutoff = TimeUtils.now(clock).minus(properties.getHeartRate().getAckGrace());
        for (String runId : alertRepository.findRunIdsWithOpenAlertBefore(cutoff)) {
            handle(runId);
        }
    }

    private void handle(String runId) {
        try {
            safetyService.handleExpired(runId);
        } catch (Exception e) {
            log.error("Failed to handle expired heart-rate alert of run {}", runId, e);
        }
    }
}
