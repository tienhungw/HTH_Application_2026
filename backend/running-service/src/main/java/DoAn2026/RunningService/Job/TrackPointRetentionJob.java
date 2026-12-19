package DoAn2026.RunningService.Job;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.RunningProperties;
import DoAn2026.RunningService.Configuration.RunningServiceProperties.TrackProperties;
import DoAn2026.RunningService.Entity.Run;
import DoAn2026.RunningService.Entity.RunHeartRateSeries;
import DoAn2026.RunningService.Enums.TrackSource;
import DoAn2026.RunningService.Repository.RunHeartRateSeriesRepository;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Repository.RunTrackPointRepository;
import DoAn2026.RunningService.Utils.HeartRateSeriesBuilder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Dọn điểm GPS chi tiết (run_track_points) của buổi chạy đã kết thúc quá app.running.track.retention, khi bản tóm tắt đã
 * có (track_geom, run_splits, run_heart_rate_series). Chạy mỗi đêm (retention-cron, giờ Việt Nam); nhiều instance thì chỉ
 * bên lấy được khóa Redis (SET NX PX) chạy.
 * <ol>
 *   <li>Backfill chuỗi nhịp tim cho buổi đã kết thúc còn thiếu (buổi trước bản này) từ điểm hiện có: không bao giờ xóa điểm
 *       của buổi chưa có chuỗi.</li>
 *   <li>Chọn tối đa retention-run-batch buổi đủ điều kiện (RunTrackPointRepository.findRunsReadyForPointCleanup), xóa điểm
 *       của chúng theo lô retention-batch-size dòng, mỗi lô một transaction ngắn; lặp tới hết.</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrackPointRetentionJob {

    private final RunTrackPointRepository pointRepository;
    private final RunRepository runRepository;
    private final RunHeartRateSeriesRepository seriesRepository;
    private final StringRedisTemplate redis;
    private final TransactionTemplate transactionTemplate;
    private final RunningProperties properties;
    private final Clock clock;

    public record Result(boolean ran, int seriesBackfilled, int runsCleaned, long rowsDeleted, int batches) {
    }

    @Scheduled(cron = "${app.running.track.retention-cron:0 15 3 * * *}",
            zone = "${app.running.track.retention-zone:Asia/Ho_Chi_Minh}")
    public void scheduled() {
        if (!properties.getTrack().isRetentionEnabled()) {
            return;
        }
        try {
            run();
        } catch (Exception e) {
            log.error("Track point retention failed", e);
        }
    }

    public Result run() {
        TrackProperties track = properties.getTrack();
        String token = Ids.newId();
        if (!acquireLock(token, track.getRetentionLockTtl())) {
            log.info("Track point retention skipped: another instance holds the lock");
            return new Result(false, 0, 0, 0, 0);
        }
        try {
            int backfilled = backfillHeartRateSeries(track);
            LocalDateTime now = TimeUtils.now(clock);
            LocalDateTime cutoff = now.minus(track.getRetention());
            LocalDateTime suspectedCutoff = now.minus(track.getRetentionSuspected());
            LocalDateTime cheatCutoff = now.minus(track.getRetentionConfirmedCheat());
            int runs = 0;
            long rows = 0;
            int batches = 0;
            while (true) {
                List<String> runIds = pointRepository.findRunsReadyForPointCleanup(cutoff, suspectedCutoff, cheatCutoff,
                        track.getRetentionRunBatch());
                if (runIds.isEmpty()) {
                    break;
                }
                long roundRows = 0;
                int deleted;
                do {
                    Integer count = transactionTemplate.execute(status ->
                            pointRepository.deleteBatchOfRuns(runIds, track.getRetentionBatchSize()));
                    deleted = count == null ? 0 : count;
                    if (deleted > 0) {
                        roundRows += deleted;
                        batches++;
                    }
                } while (deleted > 0);
                rows += roundRows;
                runs += runIds.size();
                if (roundRows == 0) {
                    // Không xóa được gì (không nên xảy ra): dừng để không lặp vô hạn
                    log.warn("Track point retention made no progress on runs {}", runIds);
                    break;
                }
            }
            log.info("Track point retention: {} heart-rate series backfilled, {} rows deleted from {} runs in {} batches",
                    backfilled, rows, runs, batches);
            return new Result(true, backfilled, runs, rows, batches);
        } finally {
            releaseLock(token);
        }
    }

    /**
     * Buổi đã kết thúc có điểm nhịp tim mà chưa có run_heart_rate_series: tính từ điểm hiện có (buổi trước Prompt 10 còn
     * đủ điểm). Một buổi lỗi thì bỏ qua; một vòng không tiến triển thì dừng (lần sau thử lại).
     */
    int backfillHeartRateSeries(TrackProperties track) {
        Duration interval = track.getHeartRateSeriesInterval();
        int total = 0;
        while (true) {
            List<String> runIds = pointRepository.findFinishedRunsWithoutHeartRateSeries(track.getRetentionRunBatch());
            int done = 0;
            for (String runId : runIds) {
                try {
                    Boolean saved = transactionTemplate.execute(status -> runRepository.findById(runId)
                            .map(run -> saveSeries(run, interval)).orElse(false));
                    done += Boolean.TRUE.equals(saved) ? 1 : 0;
                } catch (Exception e) {
                    log.warn("Cannot backfill heart-rate series of run {}: {}", runId, e.getMessage());
                }
            }
            total += done;
            if (runIds.size() < track.getRetentionRunBatch() || done == 0) {
                return total;
            }
        }
    }

    private boolean saveSeries(Run run, Duration interval) {
        List<long[]> samples = HeartRateSeriesBuilder.build(run.getStartedAt(),
                pointRepository.findByRunIdAndHeartRateIsNotNullOrderByRecordedAtAscIdAsc(run.getId()), interval);
        if (samples.isEmpty()) {
            return false;
        }
        seriesRepository.save(RunHeartRateSeries.builder()
                .runId(run.getId())
                .sampleIntervalS((short) interval.toSeconds())
                .samples(samples)
                .source(run.getTrackSource() == null ? TrackSource.FULL : run.getTrackSource())
                .createdAt(TimeUtils.now(clock))
                .build());
        return true;
    }

    private boolean acquireLock(String token, Duration ttl) {
        try {
            return Boolean.TRUE.equals(redis.opsForValue()
                    .setIfAbsent(RedisKeys.runningTrackRetentionLock(), token, ttl));
        } catch (Exception e) {
            // Không có khóa thì không chạy: xóa nhầm hai lần không hại nhưng hai instance cùng quét thì tốn tài nguyên
            log.warn("Track point retention skipped: Redis unavailable ({})", e.getMessage());
            return false;
        }
    }

    private void releaseLock(String token) {
        try {
            String key = RedisKeys.runningTrackRetentionLock();
            if (token.equals(redis.opsForValue().get(key))) {
                redis.delete(key);
            }
        } catch (Exception e) {
            // Khóa tự hết hạn sau retention-lock-ttl
            log.debug("Cannot release track retention lock: {}", e.getMessage());
        }
    }
}
