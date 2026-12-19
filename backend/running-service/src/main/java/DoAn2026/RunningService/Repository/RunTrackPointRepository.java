package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunTrackPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface RunTrackPointRepository extends JpaRepository<RunTrackPoint, Long> {

    List<RunTrackPoint> findByRunIdOrderByRecordedAtAscIdAsc(String runId);

    @Query("""
            select p from RunTrackPoint p
            where p.runId = :runId and p.accepted = true and p.latitude is not null
            order by p.recordedAt, p.id""")
    List<RunTrackPoint> findAcceptedWithCoordinates(@Param("runId") String runId);

    // Biểu đồ nhịp tim (kể cả mẫu không có GPS hoặc lúc tạm dừng)
    List<RunTrackPoint> findByRunIdAndHeartRateIsNotNullOrderByRecordedAtAscIdAsc(String runId);

    // Dựng lại trạng thái đang chạy khi mất Redis
    List<RunTrackPoint> findTop30ByRunIdOrderByRecordedAtDescIdDesc(String runId);

    // ---------- Dọn điểm chi tiết (TrackPointRetentionJob) ----------

    /**
     * Buổi chạy đã hết hạn giữ điểm chi tiết và đã có bản tóm tắt: còn điểm trong bảng; FINISHED thì đã có track_geom (hoặc
     * không đủ 2 điểm để có) và đã có chuỗi nhịp tim (hoặc không có mẫu nhịp tim). DISCARDED không có trang nào đọc nên
     * không cần tóm tắt (discard không đặt finished_at: tính từ started_at). Hạn theo integrity_status: SUSPECTED giữ tới
     * khi được xem xét (tối đa suspectedCutoff), CONFIRMED_CHEAT tới cheatCutoff.
     */
    @Query(value = """
            SELECT r.id FROM runs r
            WHERE EXISTS (SELECT 1 FROM run_track_points p WHERE p.run_id = r.id)
              AND ((r.status = 'DISCARDED' AND COALESCE(r.finished_at, r.started_at) < :cutoff)
                OR (r.status = 'FINISHED'
                    AND ((r.integrity_status IN ('CLEAN', 'CLEARED') AND r.finished_at < :cutoff)
                      OR (r.integrity_status = 'SUSPECTED' AND r.finished_at < :suspectedCutoff)
                      OR (r.integrity_status = 'CONFIRMED_CHEAT' AND r.finished_at < :cheatCutoff))
                    AND (r.track_geom IS NOT NULL
                      OR (SELECT count(*) FROM run_track_points q
                          WHERE q.run_id = r.id AND q.accepted AND q.latitude IS NOT NULL) < 2)
                    AND (EXISTS (SELECT 1 FROM run_heart_rate_series s WHERE s.run_id = r.id)
                      OR NOT EXISTS (SELECT 1 FROM run_track_points h
                                     WHERE h.run_id = r.id AND h.heart_rate IS NOT NULL))))
            ORDER BY r.started_at
            LIMIT :limit""", nativeQuery = true)
    List<String> findRunsReadyForPointCleanup(@Param("cutoff") LocalDateTime cutoff,
                                              @Param("suspectedCutoff") LocalDateTime suspectedCutoff,
                                              @Param("cheatCutoff") LocalDateTime cheatCutoff,
                                              @Param("limit") int limit);

    // Buổi đã kết thúc còn điểm có nhịp tim nhưng chưa có chuỗi nhịp tim rút gọn (buổi trước Prompt 10): cần backfill
    @Query(value = """
            SELECT r.id FROM runs r
            WHERE r.status = 'FINISHED'
              AND NOT EXISTS (SELECT 1 FROM run_heart_rate_series s WHERE s.run_id = r.id)
              AND EXISTS (SELECT 1 FROM run_track_points h WHERE h.run_id = r.id AND h.heart_rate IS NOT NULL)
            ORDER BY r.started_at
            LIMIT :limit""", nativeQuery = true)
    List<String> findFinishedRunsWithoutHeartRateSeries(@Param("limit") int limit);

    // Một lô: xóa tối đa batchSize dòng của các buổi đã chọn (mỗi lô một transaction ngắn)
    @Modifying
    @Query(value = """
            DELETE FROM run_track_points
            WHERE id IN (SELECT id FROM run_track_points WHERE run_id IN (:runIds) LIMIT :batchSize)""",
            nativeQuery = true)
    int deleteBatchOfRuns(@Param("runIds") Collection<String> runIds, @Param("batchSize") int batchSize);
}
