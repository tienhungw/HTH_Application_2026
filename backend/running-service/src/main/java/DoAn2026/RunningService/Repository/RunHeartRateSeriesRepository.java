package DoAn2026.RunningService.Repository;

import DoAn2026.RunningService.Entity.RunHeartRateSeries;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RunHeartRateSeriesRepository extends JpaRepository<RunHeartRateSeries, String> {
}
