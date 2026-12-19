package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunHeartRateAlert;
import DoAn2026.RunningService.Enums.AlertOutcome;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HeartRateAlertRepository extends JpaRepository<RunHeartRateAlert, String> {

    Optional<RunHeartRateAlert> findFirstByRunIdAndOutcomeIsNull(String runId);

    Optional<RunHeartRateAlert> findByIdAndRunIdAndOutcomeIsNull(String id, String runId);

    List<RunHeartRateAlert> findByRunIdOrderByStartedAtAsc(String runId);

    // Dựng lại trạng thái khi mất Redis: các cảnh báo gần nhất, mới nhất trước
    List<RunHeartRateAlert> findTop20ByRunIdOrderByStartedAtDesc(String runId);

    // Dự phòng khi mất sorted set hạn trong Redis: cảnh báo còn mở đã quá hạn
    @Query("select a.runId from RunHeartRateAlert a where a.outcome is null and a.deadlineAt < :cutoff")
    List<String> findRunIdsWithOpenAlertBefore(@Param("cutoff") LocalDateTime cutoff);

    /**
     * Đóng cảnh báo nếu còn mở. Trả 0 khi bên khác (bấm "Tắt", job hết hạn, kết thúc buổi chạy) đã đóng trước.
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update RunHeartRateAlert a set a.outcome = :outcome, a.endedAt = :endedAt
            where a.id = :id and a.outcome is null""")
    int close(@Param("id") String id, @Param("outcome") AlertOutcome outcome, @Param("endedAt") LocalDateTime endedAt);

    @Modifying(flushAutomatically = true)
    @Query("""
            update RunHeartRateAlert a set a.outcome = :outcome, a.endedAt = :endedAt
            where a.runId = :runId and a.outcome is null""")
    int closeOpenOfRun(@Param("runId") String runId, @Param("outcome") AlertOutcome outcome,
                       @Param("endedAt") LocalDateTime endedAt);
}
