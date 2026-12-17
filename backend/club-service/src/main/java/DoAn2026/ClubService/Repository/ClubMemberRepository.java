package DoAn2026.ClubService.Repository;

import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ClubMemberRepository extends JpaRepository<ClubMember, Long> {

    // Thứ tự vai trò: Leader, Collaborator, Member (cao xuống thấp)
    String ROLE_RANK = "CASE m.role WHEN DoAn2026.ClubService.Enums.ClubRole.LEADER THEN 0 "
            + "WHEN DoAn2026.ClubService.Enums.ClubRole.COLLABORATOR THEN 1 ELSE 2 END";

    String KEYWORD_MATCH = "AND (lower(c.name) LIKE :pattern ESCAPE '\\' OR lower(c.clubCode) LIKE :pattern ESCAPE '\\')";

    Optional<ClubMember> findByClubIdAndUserId(String clubId, String userId);

    boolean existsByClubIdAndUserId(String clubId, String userId);

    Optional<ClubMember> findFirstByClubIdAndRole(String clubId, ClubRole role);

    List<ClubMember> findByClubIdInAndRole(Collection<String> clubIds, ClubRole role);

    List<ClubMember> findByUserIdAndClubIdIn(String userId, Collection<String> clubIds);

    List<ClubMember> findByUserId(String userId);

    @Query("SELECT m.userId FROM ClubMember m WHERE m.clubId = :clubId")
    List<String> findUserIdsByClubId(@Param("clubId") String clubId);

    @Query("SELECT m.userId FROM ClubMember m WHERE m.clubId = :clubId AND m.role IN :roles")
    List<String> findUserIdsByClubIdAndRoleIn(@Param("clubId") String clubId, @Param("roles") Collection<ClubRole> roles);

    // Giới hạn tham gia và giới hạn làm Leader tính trên CLB chưa bị xóa (kể cả đang tạm khóa)
    @Query("SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED")
    long countAliveMemberships(@Param("userId") String userId);

    @Query("SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND m.role = DoAn2026.ClubService.Enums.ClubRole.LEADER "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED")
    long countAliveLedClubs(@Param("userId") String userId);

    // Trang "Xem thông tin bạn bè": chỉ đếm CLB đang hoạt động
    @Query("SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND c.status = DoAn2026.ClubService.Enums.ClubStatus.ACTIVE")
    long countActiveMemberships(@Param("userId") String userId);

    @Query("SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND m.role = DoAn2026.ClubService.Enums.ClubRole.LEADER "
            + "AND c.status = DoAn2026.ClubService.Enums.ClubStatus.ACTIVE")
    long countActiveLedClubs(@Param("userId") String userId);

    // Số CLB đang làm Leader của nhiều người trong một truy vấn (danh sách yêu cầu của admin)
    @Query("SELECT m.userId AS userId, count(m) AS total FROM ClubMember m, Club c WHERE c.id = m.clubId "
            + "AND m.userId IN :userIds AND m.role = DoAn2026.ClubService.Enums.ClubRole.LEADER "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED GROUP BY m.userId")
    List<UserCount> countAliveLedClubsByUsers(@Param("userIds") Collection<String> userIds);

    /**
     * Thành viên của CLB lọc theo tên (bảng bản sao club_users), vai trò cao trước rồi vào sớm trước.
     * Hai biến thể có/không lọc vai trò: tham số enum null trong JPQL dễ lỗi kiểu dữ liệu trên PostgreSQL.
     */
    @Query(value = "SELECT m FROM ClubMember m, ClubUser u WHERE u.userId = m.userId AND m.clubId = :clubId "
            + "AND lower(u.displayName) LIKE :pattern ESCAPE '\\' ORDER BY " + ROLE_RANK + ", m.joinedAt, m.id",
            countQuery = "SELECT count(m) FROM ClubMember m, ClubUser u WHERE u.userId = m.userId "
                    + "AND m.clubId = :clubId AND lower(u.displayName) LIKE :pattern ESCAPE '\\'")
    Page<ClubMember> findMembers(@Param("clubId") String clubId, @Param("pattern") String pattern, Pageable pageable);

    @Query(value = "SELECT m FROM ClubMember m, ClubUser u WHERE u.userId = m.userId AND m.clubId = :clubId "
            + "AND m.role = :role AND lower(u.displayName) LIKE :pattern ESCAPE '\\' ORDER BY m.joinedAt, m.id",
            countQuery = "SELECT count(m) FROM ClubMember m, ClubUser u WHERE u.userId = m.userId "
                    + "AND m.clubId = :clubId AND m.role = :role AND lower(u.displayName) LIKE :pattern ESCAPE '\\'")
    Page<ClubMember> findMembersWithRole(@Param("clubId") String clubId, @Param("role") ClubRole role,
                                         @Param("pattern") String pattern, Pageable pageable);

    // CLB mình tham gia (đang hoạt động hoặc tạm khóa): vai trò cao trước rồi theo tên
    @Query(value = "SELECT m FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED ORDER BY " + ROLE_RANK + ", lower(c.name), c.id",
            countQuery = "SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
                    + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED")
    Page<ClubMember> findMyMemberships(@Param("userId") String userId, Pageable pageable);

    @Query(value = "SELECT m FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId AND m.role = :role "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED ORDER BY lower(c.name), c.id",
            countQuery = "SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
                    + "AND m.role = :role AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED")
    Page<ClubMember> findMyMembershipsWithRole(@Param("userId") String userId, @Param("role") ClubRole role,
                                               Pageable pageable);

    // Như trên, kèm từ khóa (pattern đã lower + escape bằng TextUtils.likePattern) trong tên hoặc mã CLB
    @Query(value = "SELECT m FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED " + KEYWORD_MATCH
            + " ORDER BY " + ROLE_RANK + ", lower(c.name), c.id",
            countQuery = "SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
                    + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED " + KEYWORD_MATCH)
    Page<ClubMember> findMyMembershipsMatching(@Param("userId") String userId, @Param("pattern") String pattern,
                                               Pageable pageable);

    @Query(value = "SELECT m FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId AND m.role = :role "
            + "AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED " + KEYWORD_MATCH
            + " ORDER BY lower(c.name), c.id",
            countQuery = "SELECT count(m) FROM ClubMember m, Club c WHERE c.id = m.clubId AND m.userId = :userId "
                    + "AND m.role = :role AND c.status <> DoAn2026.ClubService.Enums.ClubStatus.DELETED " + KEYWORD_MATCH)
    Page<ClubMember> findMyMembershipsWithRoleMatching(@Param("userId") String userId, @Param("role") ClubRole role,
                                                       @Param("pattern") String pattern, Pageable pageable);

    /**
     * Người kế nhiệm khi Leader xóa tài khoản: Collaborator vào sớm nhất, không có thì Member vào sớm nhất,
     * chỉ người còn ACTIVE.
     */
    @Query("SELECT m FROM ClubMember m, ClubUser u WHERE u.userId = m.userId AND m.clubId = :clubId "
            + "AND m.userId <> :excludedUserId AND m.role <> DoAn2026.ClubService.Enums.ClubRole.LEADER "
            + "AND u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE "
            + "ORDER BY CASE m.role WHEN DoAn2026.ClubService.Enums.ClubRole.COLLABORATOR THEN 0 ELSE 1 END, m.joinedAt, m.id")
    List<ClubMember> findSuccessorCandidates(@Param("clubId") String clubId, @Param("excludedUserId") String excludedUserId,
                                             Pageable pageable);

    interface UserCount {
        String getUserId();

        long getTotal();
    }
}
