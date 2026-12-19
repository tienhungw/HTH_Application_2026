package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunIntegrityFlag;
import DoAn2026.RunningService.Enums.IntegrityReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface RunIntegrityFlagRepository extends JpaRepository<RunIntegrityFlag, Long> {

    List<RunIntegrityFlag> findByRunIdOrderByStartedAtAsc(String runId);

    List<RunIntegrityFlag> findByRunIdInOrderByStartedAtAsc(Collection<String> runIds);

    boolean existsByRunIdAndReason(String runId, IntegrityReason reason);

    // Thống kê admin: số buổi chạy bị gắn cờ theo lý do (một buổi nhiều khoảng cùng lý do chỉ tính một)
    @Query("SELECT f.reason AS reason, COUNT(DISTINCT f.runId) AS total FROM RunIntegrityFlag f "
            + "WHERE f.createdAt >= :since GROUP BY f.reason")
    List<ReasonCount> countRunsByReasonSince(@Param("since") LocalDateTime since);

    interface ReasonCount {
        IntegrityReason getReason();

        long getTotal();
    }
}
