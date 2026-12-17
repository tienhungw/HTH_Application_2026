package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubActivity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ClubActivityRepository extends JpaRepository<ClubActivity, Long> {

    Page<ClubActivity> findByClubIdOrderByCreatedAtDescIdDesc(String clubId, Pageable pageable);

    boolean existsByClubIdAndRunId(String clubId, String runId);

    Optional<ClubActivity> findByIdAndClubId(Long id, String clubId);

    // Tổng của mỗi người trong khoảng [from, to) theo giờ bắt đầu buổi chạy; nhiều km trước, rồi nhiều buổi
    @Query("SELECT a.userId AS userId, sum(a.distanceMeters) AS distance, sum(a.durationSeconds) AS duration, "
            + "count(a) AS runs FROM ClubActivity a WHERE a.clubId = :clubId AND a.startedAt >= :from "
            + "AND a.startedAt < :to GROUP BY a.userId ORDER BY sum(a.distanceMeters) DESC, count(a) DESC, a.userId")
    List<UserTotal> totalsByUser(@Param("clubId") String clubId, @Param("from") LocalDateTime from,
                                 @Param("to") LocalDateTime to);

    @Modifying
    @Query("DELETE FROM ClubActivity a WHERE a.userId = :userId")
    int deleteAllOfUser(@Param("userId") String userId);

    interface UserTotal {
        String getUserId();

        Long getDistance();

        Long getDuration();

        Long getRuns();
    }
}
