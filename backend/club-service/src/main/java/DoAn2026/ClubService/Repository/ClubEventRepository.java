package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubEventRepository extends JpaRepository<ClubEvent, String>, JpaSpecificationExecutor<ClubEvent> {

    // Đang diễn ra trước, rồi sắp diễn ra; trong nhóm theo giờ bắt đầu, rồi nhiều người tham gia
    String HIGHLIGHT_ORDER = " ORDER BY CASE WHEN e.startAt <= :now THEN 0 ELSE 1 END, e.startAt, e.participantCount DESC, e.id";

    Optional<ClubEvent> findByIdAndClubId(String id, String clubId);

    /**
     * Tham gia: cộng 1 chỉ khi còn chỗ, trong một câu lệnh nên hai người tham gia cùng lúc không vượt giới hạn.
     *
     * @return 1 nếu cộng được, 0 nếu sự kiện đã đủ người
     */
    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE club_events SET participant_count = participant_count + 1 WHERE id = :id "
            + "AND (max_participants IS NULL OR participant_count < max_participants)", nativeQuery = true)
    int incrementParticipantCount(@Param("id") String id);

    @Modifying(flushAutomatically = true)
    @Query(value = "UPDATE club_events SET participant_count = participant_count - 1 WHERE id = :id "
            + "AND participant_count > 0", nativeQuery = true)
    int decrementParticipantCount(@Param("id") String id);

    // Job mỗi 5 phút: một câu UPDATE thay vì tải từng sự kiện
    @Modifying
    @Query("UPDATE ClubEvent e SET e.status = DoAn2026.ClubService.Enums.ClubEventStatus.EXPIRED "
            + "WHERE e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PENDING_APPROVAL AND e.startAt <= :now")
    int expireOverduePending(@Param("now") LocalDateTime now);

    // Xóa CLB: sự kiện đã đăng chưa kết thúc bị hủy (trả về số dòng để giảm published_event_count)
    @Modifying
    @Query("UPDATE ClubEvent e SET e.status = DoAn2026.ClubService.Enums.ClubEventStatus.CANCELLED, "
            + "e.statusReason = :reason WHERE e.clubId = :clubId "
            + "AND e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PUBLISHED AND e.endAt > :now")
    int cancelUnfinishedPublished(@Param("clubId") String clubId, @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Modifying
    @Query("UPDATE ClubEvent e SET e.status = DoAn2026.ClubService.Enums.ClubEventStatus.CANCELLED, "
            + "e.statusReason = :reason WHERE e.clubId = :clubId "
            + "AND e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PENDING_APPROVAL")
    int cancelPending(@Param("clubId") String clubId, @Param("reason") String reason);

    // Trang chủ: sự kiện đã đăng, chưa kết thúc, của các CLB mình tham gia
    @Query("SELECT e FROM ClubEvent e, Club c WHERE c.id = e.clubId AND e.clubId IN :clubIds "
            + "AND c.status = DoAn2026.ClubService.Enums.ClubStatus.ACTIVE "
            + "AND e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PUBLISHED AND e.endAt > :now" + HIGHLIGHT_ORDER)
    List<ClubEvent> findHighlightsInClubs(@Param("clubIds") Collection<String> clubIds, @Param("now") LocalDateTime now,
                                          Pageable pageable);

    // Bổ sung cho trang chủ: CLB công khai, nhiều người tham gia nhất; excludeIds không được rỗng (NOT IN ())
    @Query("SELECT e FROM ClubEvent e, Club c WHERE c.id = e.clubId "
            + "AND c.status = DoAn2026.ClubService.Enums.ClubStatus.ACTIVE "
            + "AND c.visibility = DoAn2026.ClubService.Enums.ClubVisibility.PUBLIC "
            + "AND e.status = DoAn2026.ClubService.Enums.ClubEventStatus.PUBLISHED AND e.endAt > :now "
            + "AND e.id NOT IN :excludeIds ORDER BY e.participantCount DESC, e.startAt, e.id")
    List<ClubEvent> findPopularPublic(@Param("excludeIds") Collection<String> excludeIds, @Param("now") LocalDateTime now,
                                      Pageable pageable);

    /**
     * Sự kiện mình đã tham gia ở các CLB chưa xóa. phase: ALL, UPCOMING, ONGOING, ENDED (chuỗi thay cho enum null:
     * tham số enum null trong JPQL dễ lỗi kiểu trên PostgreSQL). Đang diễn ra trước, rồi sắp diễn ra, rồi đã kết thúc.
     */
    @Query(value = "SELECT e FROM ClubEvent e, ClubEventParticipant p, Club c WHERE p.eventId = e.id AND c.id = e.clubId "
            + "AND p.userId = :userId AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED "
            + "AND (:phase = 'ALL' OR (:phase = 'UPCOMING' AND e.startAt > :now) "
            + "OR (:phase = 'ONGOING' AND e.startAt <= :now AND e.endAt > :now) OR (:phase = 'ENDED' AND e.endAt <= :now)) "
            + "ORDER BY CASE WHEN e.startAt <= :now AND e.endAt > :now THEN 0 WHEN e.startAt > :now THEN 1 ELSE 2 END, "
            + "e.startAt, e.id",
            countQuery = "SELECT count(e) FROM ClubEvent e, ClubEventParticipant p, Club c WHERE p.eventId = e.id "
                    + "AND c.id = e.clubId AND p.userId = :userId AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED "
                    + "AND (:phase = 'ALL' OR (:phase = 'UPCOMING' AND e.startAt > :now) "
                    + "OR (:phase = 'ONGOING' AND e.startAt <= :now AND e.endAt > :now) OR (:phase = 'ENDED' AND e.endAt <= :now))")
    Page<ClubEvent> findJoinedBy(@Param("userId") String userId, @Param("phase") String phase, @Param("now") LocalDateTime now,
                                 Pageable pageable);
}
