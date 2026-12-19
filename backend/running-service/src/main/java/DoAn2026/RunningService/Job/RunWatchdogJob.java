package DoAn2026.RunningService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Service.RunSessionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.function.Predicate;

/**
 * Mỗi phút kết thúc AUTO_ABANDONED các buổi bị bỏ dở: tạm dừng quá lâu, hoặc đang chạy mà không còn dữ liệu
 * (tắt thiết bị rồi quên kết thúc). Không để buổi treo mãi chặn người dùng bắt đầu buổi mới.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunWatchdogJob {

    private final RunRepository runRepository;
    private final RunSessionService sessionService;
    private final TransactionTemplate transactionTemplate;
    private final RunningProperties properties;
    private final Clock clock;

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    public void finishAbandonedRuns() {
        LocalDateTime now = TimeUtils.now(clock);
        LocalDateTime pausedCutoff = now.minus(properties.getAbandonPausedAfter());
        LocalDateTime noDataCutoff = now.minus(properties.getAbandonNoDataAfter());
        for (String runId : runRepository.findPausedSince(pausedCutoff)) {
            abandon(runId, run -> run.getStatus() == RunStatus.PAUSED);
        }
        for (String runId : runRepository.findRunningWithoutDataSince(noDataCutoff)) {
            abandon(runId, run -> run.getStatus() == RunStatus.RUNNING
                    && (run.getLastPointAt() != null ? run.getLastPointAt() : run.getStartedAt()).isBefore(noDataCutoff));
        }
    }

    // Mỗi buổi một transaction: một buổi lỗi không chặn các buổi khác
    private void abandon(String runId, Predicate<Run> stillAbandoned) {
        try {
            transactionTemplate.executeWithoutResult(tx -> runRepository.lockById(runId)
                    // Kiểm tra lại sau khi khóa: có thể vừa nhận dữ liệu hoặc người dùng vừa bấm tiếp tục
                    .filter(stillAbandoned)
                    .ifPresent(run -> sessionService.finishBySystem(run, FinishReason.AUTO_ABANDONED, TimeUtils.now(clock))));
        } catch (Exception e) {
            log.error("Failed to finish abandoned run {}", runId, e);
        }
    }
}
