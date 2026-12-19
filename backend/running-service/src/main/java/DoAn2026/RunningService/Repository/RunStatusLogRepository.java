package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunStatusLog;
import DoAn2026.RunningService.Enums.RunStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RunStatusLogRepository extends JpaRepository<RunStatusLog, Long> {

    List<RunStatusLog> findByRunIdOrderByCreatedAtAscIdAsc(String runId);

    // Số lần tạm dừng = số đoạn đã kết thúc: chỉ số đoạn hiện tại (dựng lại khi mất Redis)
    long countByRunIdAndToStatus(String runId, RunStatus toStatus);
}
