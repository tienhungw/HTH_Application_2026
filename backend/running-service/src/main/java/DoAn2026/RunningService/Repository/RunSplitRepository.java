package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunSplit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RunSplitRepository extends JpaRepository<RunSplit, Long> {

    List<RunSplit> findByRunIdOrderByKmIndexAsc(String runId);
}
