package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.Club;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Truy vấn gộp (native) cho thống kê CLB, thống kê admin và gợi ý CLB: mỗi số liệu một câu SQL GROUP BY
 * thay vì tải dữ liệu rồi đếm trong Java. Tháng tính theo giờ Việt Nam (server và database chạy UTC).
 */
public interface ClubStatisticsRepository extends Repository<Club, String> {

    // ---------- Thống kê một CLB ----------

    @Query(value = "SELECT role AS label, count(*) AS total FROM club_members WHERE club_id = :clubId GROUP BY role",
            nativeQuery = true)
    List<LabelCount> countMembersByRole(@Param("clubId") String clubId);

    @Query(value = "SELECT count(*) FROM club_members WHERE club_id = :clubId AND joined_at >= :since", nativeQuery = true)
    long countMembersJoinedSince(@Param("clubId") String clubId, @Param("since") LocalDateTime since);

    // Chỉ đếm thành viên còn trong CLB (rời CLB là xóa dòng)
    @Query(value = "SELECT to_char(date_trunc('month', joined_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), 'YYYY-MM') AS label, "
            + "count(*) AS total FROM club_members WHERE club_id = :clubId AND joined_at >= :since GROUP BY 1",
            nativeQuery = true)
    List<LabelCount> countMembersJoinedByMonth(@Param("clubId") String clubId, @Param("since") LocalDateTime since);

    // Sự kiện đã đăng đang diễn ra / sắp diễn ra trong một câu
    @Query(value = "SELECT count(*) FILTER (WHERE start_at <= :now AND end_at > :now) AS ongoing, "
            + "count(*) FILTER (WHERE start_at > :now) AS upcoming "
            + "FROM club_events WHERE club_id = :clubId AND status = 'PUBLISHED'", nativeQuery = true)
    EventPhaseCount countPublishedEventsByPhase(@Param("clubId") String clubId, @Param("now") LocalDateTime now);

    /**
     * Tỉ lệ tham gia của nhiều CLB trong một truy vấn: số thành viên hiện tại, số người trong đó từng tham gia
     * ít nhất một sự kiện PUBLISHED của CLB, và số sự kiện PUBLISHED (0 thì tỉ lệ = 0).
     */
    @Query(value = "SELECT m.club_id AS clubId, count(*) AS members, "
            + "count(*) FILTER (WHERE EXISTS (SELECT 1 FROM club_event_participants p JOIN club_events e ON e.id = p.event_id "
            + "WHERE e.club_id = m.club_id AND e.status = 'PUBLISHED' AND p.user_id = m.user_id)) AS participants, "
            + "(SELECT count(*) FROM club_events e2 WHERE e2.club_id = m.club_id AND e2.status = 'PUBLISHED') AS events "
            + "FROM club_members m WHERE m.club_id IN :clubIds GROUP BY m.club_id", nativeQuery = true)
    List<ParticipationCount> countParticipation(@Param("clubIds") Collection<String> clubIds);

    @Query(value = "SELECT coalesce(sum(r.distance_meters), 0) FROM club_event_runs r JOIN club_events e ON e.id = r.event_id "
            + "WHERE e.club_id = :clubId", nativeQuery = true)
    long sumEventDistance(@Param("clubId") String clubId);

    @Query(value = "SELECT r.user_id AS userId, sum(r.distance_meters) AS distance, count(*) AS runs "
            + "FROM club_event_runs r JOIN club_events e ON e.id = r.event_id "
            + "WHERE e.club_id = :clubId AND r.started_at >= :since "
            + "GROUP BY r.user_id ORDER BY sum(r.distance_meters) DESC, count(*) DESC, r.user_id LIMIT :limit",
            nativeQuery = true)
    List<RunnerTotal> findTopRunners(@Param("clubId") String clubId, @Param("since") LocalDateTime since, @Param("limit") int limit);

    // ---------- Gợi ý CLB ----------

    /**
     * Điểm gợi ý của mọi ứng viên (CLB đang hoạt động, mình chưa là thành viên, không có yêu cầu tham gia đang chờ):
     * score = bạn bè là thành viên × friendWeight + sự kiện đã đăng trong cửa sổ × eventWeight + bài đăng trong cửa sổ
     * × postWeight. friendIds không được rỗng (IN ()): nơi gọi truyền một id không tồn tại khi chưa có bạn.
     */
    @Query(value = "WITH candidates AS ("
            + " SELECT c.id, c.member_count FROM clubs c WHERE c.status = 'ACTIVE'"
            + " AND NOT EXISTS (SELECT 1 FROM club_members m WHERE m.club_id = c.id AND m.user_id = :me)"
            + " AND NOT EXISTS (SELECT 1 FROM club_join_requests j WHERE j.club_id = c.id AND j.user_id = :me"
            + "                 AND j.status = 'PENDING')"
            + "), scored AS ("
            + " SELECT k.id, k.member_count,"
            + "  (SELECT count(*) FROM club_members m WHERE m.club_id = k.id AND m.user_id IN :friendIds) AS friend_count,"
            + "  (SELECT count(*) FROM club_events e WHERE e.club_id = k.id AND e.status = 'PUBLISHED'"
            + "   AND e.start_at >= :since AND e.start_at <= :until) AS recent_events,"
            + "  (SELECT count(*) FROM club_posts p WHERE p.club_id = k.id AND p.created_at >= :since) AS recent_posts"
            + " FROM candidates k"
            + ") SELECT id AS clubId, friend_count AS friendCount,"
            + " friend_count * :friendWeight + recent_events * :eventWeight + recent_posts * :postWeight AS score"
            + " FROM scored WHERE friend_count * :friendWeight + recent_events * :eventWeight + recent_posts * :postWeight > 0"
            + " ORDER BY score DESC, member_count DESC, id LIMIT :limit", nativeQuery = true)
    List<SuggestionScore> scoreSuggestions(@Param("me") String me,
                                           @Param("friendIds") Collection<String> friendIds,
                                           @Param("since") LocalDateTime since,
                                           @Param("until") LocalDateTime until,
                                           @Param("friendWeight") int friendWeight,
                                           @Param("eventWeight") int eventWeight,
                                           @Param("postWeight") int postWeight,
                                           @Param("limit") int limit);

    // Bổ sung khi chưa đủ: CLB công khai đông thành viên nhất; excludeIds không được rỗng (NOT IN ())
    @Query(value = "SELECT c.id FROM clubs c WHERE c.status = 'ACTIVE' AND c.visibility = 'PUBLIC' AND c.id NOT IN :excludeIds"
            + " AND NOT EXISTS (SELECT 1 FROM club_members m WHERE m.club_id = c.id AND m.user_id = :me)"
            + " AND NOT EXISTS (SELECT 1 FROM club_join_requests j WHERE j.club_id = c.id AND j.user_id = :me"
            + "                 AND j.status = 'PENDING')"
            + " ORDER BY c.member_count DESC, c.id LIMIT :limit", nativeQuery = true)
    List<String> findPopularPublicClubIds(@Param("me") String me, @Param("excludeIds") Collection<String> excludeIds,
                                        @Param("limit") int limit);

    // Bạn bè là thành viên của cả danh sách CLB gợi ý trong một truy vấn (vào sớm trước)
    @Query(value = "SELECT m.club_id AS clubId, m.user_id AS userId FROM club_members m "
            + "WHERE m.club_id IN :clubIds AND m.user_id IN :friendIds ORDER BY m.joined_at", nativeQuery = true)
    List<ClubUserPair> findFriendMemberships(@Param("clubIds") Collection<String> clubIds,
                                             @Param("friendIds") Collection<String> friendIds);

    // ---------- Thống kê admin ----------

    @Query(value = "SELECT status AS label, count(*) AS total FROM clubs GROUP BY status", nativeQuery = true)
    List<LabelCount> countClubsByStatus();

    @Query(value = "SELECT visibility AS label, count(*) AS total FROM clubs WHERE status <> 'DELETED' GROUP BY visibility",
            nativeQuery = true)
    List<LabelCount> countAliveClubsByVisibility();

    @Query(value = "SELECT to_char(date_trunc('month', founded_at AT TIME ZONE 'Asia/Ho_Chi_Minh'), 'YYYY-MM') AS label, "
            + "count(*) AS total FROM clubs WHERE founded_at >= :since GROUP BY 1", nativeQuery = true)
    List<LabelCount> countClubsFoundedByMonth(@Param("since") LocalDateTime since);

    @Query(value = "SELECT status AS label, count(*) AS total FROM club_requests GROUP BY status", nativeQuery = true)
    List<LabelCount> countRequestsByStatus();

    @Query(value = "SELECT count(*) FROM club_members m JOIN clubs c ON c.id = m.club_id WHERE c.status <> 'DELETED'",
            nativeQuery = true)
    long countAliveMemberships();

    @Query(value = "SELECT status AS label, count(*) AS total FROM club_events GROUP BY status", nativeQuery = true)
    List<LabelCount> countEventsByStatus();

    @Query(value = "SELECT type AS label, count(*) AS total FROM club_events GROUP BY type", nativeQuery = true)
    List<LabelCount> countEventsByType();

    @Query(value = "SELECT count(*) FROM club_event_participants", nativeQuery = true)
    long countEventParticipants();

    @Query(value = "SELECT coalesce(sum(distance_meters), 0) FROM club_event_runs", nativeQuery = true)
    long sumAllEventDistance();

    // Đếm của admin cho một CLB (trang chi tiết)
    @Query(value = "SELECT (SELECT count(*) FROM club_join_requests WHERE club_id = :clubId AND status = 'PENDING') AS joinRequests, "
            + "(SELECT count(*) FROM club_events WHERE club_id = :clubId AND status = 'PENDING_APPROVAL') AS events",
            nativeQuery = true)
    PendingCount countPending(@Param("clubId") String clubId);

    // ---------- Projection (native: số trả về Long/BigInteger tùy driver nên dùng Number) ----------

    interface LabelCount {
        String getLabel();

        Number getTotal();
    }

    interface EventPhaseCount {
        Number getOngoing();

        Number getUpcoming();
    }

    interface ParticipationCount {
        String getClubId();

        Number getMembers();

        Number getParticipants();

        Number getEvents();
    }

    interface RunnerTotal {
        String getUserId();

        Number getDistance();

        Number getRuns();
    }

    interface SuggestionScore {
        String getClubId();

        Number getFriendCount();

        Number getScore();
    }

    interface ClubUserPair {
        String getClubId();

        String getUserId();
    }

    interface PendingCount {
        Number getJoinRequests();

        Number getEvents();
    }
}
