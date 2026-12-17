package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubEventParticipant;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubEventParticipantRepository extends JpaRepository<ClubEventParticipant, Long> {

    // Cột chung của hai bảng xếp hạng; rank null khi chưa có thành tích
    String ENTRY_COLUMNS = "p.user_id AS userId, p.total_distance_meters AS totalDistanceMeters, "
            + "p.run_count AS runCount, p.best_time_seconds AS bestTimeSeconds, p.achieved_at AS achievedAt";

    Optional<ClubEventParticipant> findByEventIdAndUserId(String eventId, String userId);

    boolean existsByEventIdAndUserId(String eventId, String userId);

    // "joined" của cả một trang sự kiện trong một truy vấn
    @Query("SELECT p.eventId FROM ClubEventParticipant p WHERE p.userId = :userId AND p.eventId IN :eventIds")
    List<String> findJoinedEventIds(@Param("userId") String userId, @Param("eventIds") Collection<String> eventIds);

    @Query("SELECT p.userId FROM ClubEventParticipant p WHERE p.eventId = :eventId")
    List<String> findUserIdsByEventId(@Param("eventId") String eventId);

    /**
     * Các lần tham gia được tính cho một buổi chạy: sự kiện đã đăng của CLB đang hoạt động, buổi chạy nằm trọn trong
     * thời gian sự kiện và bắt đầu sau lúc bấm tham gia. Khóa dòng: hai buổi chạy kết thúc gần nhau không cộng đè nhau.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM ClubEventParticipant p, ClubEvent e, Club c WHERE e.id = p.eventId AND c.id = e.clubId "
            + "AND p.userId = :userId AND e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PUBLISHED "
            + "AND c.status = DoAn2026.ClubService.Enums.ClubStatus.ACTIVE "
            + "AND e.startAt <= :startedAt AND e.endAt >= :endedAt AND p.joinedAt <= :startedAt")
    List<ClubEventParticipant> findEligibleForRunForUpdate(@Param("userId") String userId,
                                                           @Param("startedAt") LocalDateTime startedAt,
                                                           @Param("endedAt") LocalDateTime endedAt);

    /**
     * Chạy nhiều km nhất: RANK() cho cùng tổng quãng đường cùng hạng; trong cùng hạng ai đạt trước đứng trên.
     * Chưa chạy (tổng = 0) nằm cuối với rank null.
     */
    @Query(value = "SELECT " + ENTRY_COLUMNS + ", CASE WHEN p.total_distance_meters > 0 THEN "
            + "RANK() OVER (PARTITION BY p.total_distance_meters > 0 ORDER BY p.total_distance_meters DESC) END AS rank "
            + "FROM club_event_participants p WHERE p.event_id = :eventId "
            + "ORDER BY (p.total_distance_meters > 0) DESC, p.total_distance_meters DESC, p.achieved_at NULLS LAST, "
            + "p.joined_at, p.id",
            countQuery = "SELECT count(*) FROM club_event_participants WHERE event_id = :eventId",
            nativeQuery = true)
    Page<LeaderboardRow> findDistanceLeaderboard(@Param("eventId") String eventId, Pageable pageable);

    // Chạy x km nhanh nhất: thời gian tốt nhất tăng dần; chưa có buổi đủ quãng đường thì nằm cuối, rank null
    @Query(value = "SELECT " + ENTRY_COLUMNS + ", CASE WHEN p.best_time_seconds IS NOT NULL THEN "
            + "RANK() OVER (PARTITION BY p.best_time_seconds IS NOT NULL ORDER BY p.best_time_seconds) END AS rank "
            + "FROM club_event_participants p WHERE p.event_id = :eventId "
            + "ORDER BY (p.best_time_seconds IS NOT NULL) DESC, p.best_time_seconds, p.achieved_at NULLS LAST, "
            + "p.joined_at, p.id",
            countQuery = "SELECT count(*) FROM club_event_participants WHERE event_id = :eventId",
            nativeQuery = true)
    Page<LeaderboardRow> findFastestLeaderboard(@Param("eventId") String eventId, Pageable pageable);

    /**
     * Thứ hạng của một người ở nhiều sự kiện, không phụ thuộc trang đang xem: 1 + số người có thành tích tốt hơn hẳn
     * (trùng kết quả với RANK() ở trên).
     */
    @Query(value = "SELECT p.event_id AS eventId, " + ENTRY_COLUMNS + ", CASE "
            + "WHEN e.type = 'DISTANCE_CHALLENGE' AND p.total_distance_meters > 0 THEN 1 + (SELECT count(*) "
            + "FROM club_event_participants o WHERE o.event_id = p.event_id AND o.total_distance_meters > p.total_distance_meters) "
            + "WHEN e.type = 'FASTEST_TIME' AND p.best_time_seconds IS NOT NULL THEN 1 + (SELECT count(*) "
            + "FROM club_event_participants o WHERE o.event_id = p.event_id AND o.best_time_seconds < p.best_time_seconds) "
            + "END AS rank FROM club_event_participants p JOIN club_events e ON e.id = p.event_id "
            + "WHERE p.user_id = :userId AND p.event_id IN :eventIds", nativeQuery = true)
    List<LeaderboardRow> findRanksOf(@Param("userId") String userId, @Param("eventIds") Collection<String> eventIds);

    // Rời / bị xóa khỏi CLB: bỏ khỏi các sự kiện chưa bắt đầu của CLB đó (giữ thành tích ở sự kiện đã bắt đầu)
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE club_events e SET participant_count = participant_count - 1 FROM club_event_participants p "
            + "WHERE p.event_id = e.id AND p.user_id = :userId AND e.club_id = :clubId AND e.start_at > :now "
            + "AND e.participant_count > 0", nativeQuery = true)
    int decrementUpcomingOfClub(@Param("clubId") String clubId, @Param("userId") String userId, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM club_event_participants p USING club_events e WHERE p.event_id = e.id "
            + "AND p.user_id = :userId AND e.club_id = :clubId AND e.start_at > :now", nativeQuery = true)
    int deleteUpcomingOfClub(@Param("clubId") String clubId, @Param("userId") String userId, @Param("now") LocalDateTime now);

    // Xóa tài khoản: bỏ khỏi mọi sự kiện chưa kết thúc (giữ thành tích ở sự kiện đã kết thúc)
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE club_events e SET participant_count = participant_count - 1 FROM club_event_participants p "
            + "WHERE p.event_id = e.id AND p.user_id = :userId AND e.end_at > :now AND e.participant_count > 0",
            nativeQuery = true)
    int decrementUnfinished(@Param("userId") String userId, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query(value = "DELETE FROM club_event_participants p USING club_events e WHERE p.event_id = e.id "
            + "AND p.user_id = :userId AND e.end_at > :now", nativeQuery = true)
    int deleteUnfinished(@Param("userId") String userId, @Param("now") LocalDateTime now);

    /**
     * Dòng bảng xếp hạng (native query). Kiểu Object rồi đổi trong Java: driver trả số và thời gian theo nhiều kiểu
     * (Long/BigInteger, Timestamp/OffsetDateTime/LocalDateTime) tùy phiên bản.
     */
    interface LeaderboardRow {
        Object getEventId();

        Object getUserId();

        Object getTotalDistanceMeters();

        Object getRunCount();

        Object getBestTimeSeconds();

        Object getAchievedAt();

        Object getRank();
    }
}
