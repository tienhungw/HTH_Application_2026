package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubTrainingSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClubScheduleRepository extends JpaRepository<ClubTrainingSchedule, Long> {

    List<ClubTrainingSchedule> findByClubIdOrderByDayOfWeekAscStartTimeAscIdAsc(String clubId);

    List<ClubTrainingSchedule> findByClubIdAndActiveTrueOrderByDayOfWeekAscStartTimeAscIdAsc(String clubId);

    Optional<ClubTrainingSchedule> findByIdAndClubId(Long id, String clubId);

    long countByClubId(String clubId);
}
