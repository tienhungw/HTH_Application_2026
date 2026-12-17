package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubEventRun;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubEventRunRepository extends JpaRepository<ClubEventRun, Long> {

    /**
     * Mỗi buổi chạy chỉ cộng một lần cho mỗi sự kiện. ON CONFLICT DO NOTHING thay cho bắt exception:
     * lỗi unique trong transaction làm rollback cả lô (các sự kiện khác của cùng buổi chạy).
     *
     * @return 1 nếu đã chèn, 0 nếu buổi chạy đã được tính cho sự kiện này
     */
    @Modifying
    // id: BIGINT identity, database tự sinh
    @Query(value = "INSERT INTO club_event_runs (event_id, run_id, user_id, distance_meters, duration_seconds, "
            + "estimated_seconds, started_at, ended_at, created_at, integrity_status, integrity_reasons) VALUES ("
            + ":eventId, :runId, :userId, :distance, :duration, :estimated, :startedAt, :endedAt, :createdAt, "
            + ":integrityStatus, :integrityReasons) ON CONFLICT (event_id, run_id) DO NOTHING",
            nativeQuery = true)
    int insertIgnoringDuplicate(@Param("eventId") String eventId,
                                @Param("runId") String runId,
                                @Param("userId") String userId,
                                @Param("distance") long distanceMeters,
                                @Param("duration") long durationSeconds,
                                @Param("estimated") Integer estimatedSeconds,
                                @Param("startedAt") LocalDateTime startedAt,
                                @Param("endedAt") LocalDateTime endedAt,
                                @Param("createdAt") LocalDateTime createdAt,
                                @Param("integrityStatus") String integrityStatus,
                                @Param("integrityReasons") String integrityReasons);

    // Mọi sự kiện đã tính buổi chạy này (cập nhật khi Running gắn cờ hoặc admin kết luận)
    List<ClubEventRun> findByRunId(String runId);

    Optional<ClubEventRun> findByEventIdAndRunId(String eventId, String runId);

    // Leader xem xét: buổi đang bị gắn cờ hoặc đã được xem xét trong sự kiện, mới nhất trước
    @Query("SELECT r FROM ClubEventRun r WHERE r.eventId = :eventId AND (r.integrityStatus = "
            + "DoAn2026.Common.Enums.RunIntegrityStatus.SUSPECTED OR r.reviewDecision IS NOT NULL) "
            + "ORDER BY r.startedAt DESC")
    List<ClubEventRun> findFlaggedOrReviewed(@Param("eventId") String eventId);

    // Bảng xếp hạng: buổi đang gắn cờ (chưa được leader xem xét) của các người trên trang
    @Query("SELECT r FROM ClubEventRun r WHERE r.eventId = :eventId AND r.userId IN :userIds AND r.integrityStatus = "
            + "DoAn2026.Common.Enums.RunIntegrityStatus.SUSPECTED AND r.reviewDecision IS NULL")
    List<ClubEventRun> findFlaggedOf(@Param("eventId") String eventId, @Param("userIds") Collection<String> userIds);

    List<ClubEventRun> findByEventIdAndUserIdOrderByStartedAtDesc(String eventId, String userId);
}
