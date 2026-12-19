package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.Run;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Truy vấn tổng hợp cho trang chủ, thống kê cá nhân và admin. Chỉ buổi FINISHED và counted mới là thành tích;
 * buổi admin kết luận gian lận (integrity_status = CONFIRMED_CHEAT) không được tính.
 * Ngày/tháng tính theo giờ Việt Nam (date_trunc trên started_at AT TIME ZONE 'Asia/Ho_Chi_Minh').
 */
public interface RunStatisticsRepository extends Repository<Run, String> {

    @Query(value = """
            SELECT count(*) AS runCount, coalesce(sum(distance_m), 0) AS distanceM
            FROM runs WHERE user_id = :userId AND status = 'FINISHED' AND counted AND integrity_status <> 'CONFIRMED_CHEAT' AND started_at >= :from""",
            nativeQuery = true)
    Totals userTotalsSince(@Param("userId") String userId, @Param("from") LocalDateTime from);

    /**
     * Một truy vấn cho cả khoảng thống kê: mỗi ô (ngày hoặc tháng) một dòng kèm tổng, quãng đường dài nhất và
     * nhịp độ tốt nhất (buổi ≥ 1 km) của ô; gộp các ô ra số liệu cả khoảng ở Java.
     */
    @Query(value = """
            SELECT to_char(date_trunc(:unit, started_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), :format) AS label,
                   count(*) AS runCount,
                   coalesce(sum(distance_m), 0) AS distanceM,
                   coalesce(sum(active_duration_ms), 0) AS activeDurationMs,
                   coalesce(sum(calories), 0) AS calories,
                   coalesce(max(distance_m), 0) AS longestM,
                   min(CASE WHEN distance_m >= 1000 THEN active_duration_ms / 1000.0 / (distance_m / 1000.0) END)
                       AS bestPaceSecondsPerKm
            FROM runs
            WHERE user_id = :userId AND status = 'FINISHED' AND counted AND integrity_status <> 'CONFIRMED_CHEAT'
              AND started_at >= :from AND started_at < :to
            GROUP BY 1
            ORDER BY 1""", nativeQuery = true)
    List<BucketRow> userBuckets(@Param("userId") String userId, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to,
                                @Param("unit") String unit, @Param("format") String format);

    @Query(value = """
            SELECT min(started_at) FROM runs WHERE user_id = :userId AND status = 'FINISHED' AND counted AND integrity_status <> 'CONFIRMED_CHEAT'""",
            nativeQuery = true)
    // Native query trả timestamptz dạng Instant (không tự đổi sang LocalDateTime như projection): bên gọi tự đổi sang giờ VN
    Instant firstCountedRunAt(@Param("userId") String userId);

    // ---- Admin ----

    @Query(value = """
            SELECT count(*) FILTER (WHERE status = 'FINISHED') AS totalRuns,
                   count(*) FILTER (WHERE status = 'FINISHED' AND counted AND integrity_status <> 'CONFIRMED_CHEAT') AS countedRuns,
                   coalesce(sum(distance_m) FILTER (WHERE status = 'FINISHED' AND counted AND integrity_status <> 'CONFIRMED_CHEAT'), 0) AS totalDistanceM,
                   count(*) FILTER (WHERE status IN ('RUNNING', 'PAUSED')) AS activeRuns
            FROM runs""", nativeQuery = true)
    AdminTotals adminTotals();

    @Query(value = """
            SELECT finish_reason AS label, count(*) AS count FROM runs
            WHERE status = 'FINISHED' GROUP BY finish_reason""", nativeQuery = true)
    List<LabelCount> finishReasons();

    @Query(value = """
            SELECT to_char(date_trunc('day', started_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), 'YYYY-MM-DD') AS label,
                   count(*) AS runCount, coalesce(sum(distance_m), 0) AS distanceM,
                   0 AS activeDurationMs, 0 AS calories, 0 AS longestM, NULL AS bestPaceSecondsPerKm
            FROM runs WHERE status = 'FINISHED' AND started_at >= :from AND started_at < :to
            GROUP BY 1 ORDER BY 1""", nativeQuery = true)
    List<BucketRow> adminDailyRuns(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    @Query(value = """
            SELECT outcome AS label, count(*) AS count FROM run_heart_rate_alerts
            WHERE started_at >= :from GROUP BY outcome""", nativeQuery = true)
    List<LabelCount> alertOutcomesSince(@Param("from") LocalDateTime from);

    @Query(value = """
            SELECT source AS label, count(*) AS count FROM sos_requests
            WHERE created_at >= :from GROUP BY source""", nativeQuery = true)
    List<LabelCount> sosSourcesSince(@Param("from") LocalDateTime from);

    @Query(value = "SELECT rating AS label, count(*) AS count FROM run_ratings GROUP BY rating", nativeQuery = true)
    List<RatingCount> ratingDistribution();

    interface Totals {
        long getRunCount();

        double getDistanceM();
    }

    interface BucketRow {
        String getLabel();

        long getRunCount();

        double getDistanceM();

        long getActiveDurationMs();

        double getCalories();

        double getLongestM();

        Double getBestPaceSecondsPerKm();
    }

    interface AdminTotals {
        long getTotalRuns();

        long getCountedRuns();

        double getTotalDistanceM();

        long getActiveRuns();
    }

    interface LabelCount {
        // NULL với cảnh báo còn mở (outcome chưa có)
        String getLabel();

        long getCount();
    }

    interface RatingCount {
        int getLabel();

        long getCount();
    }
}
