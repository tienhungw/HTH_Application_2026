package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.SocialUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SocialUserRepository extends JpaRepository<SocialUser, String> {

    // Chỉ người dùng thường (không gồm admin) đang ACTIVE, bỏ chính mình; dùng index ix_social_users_name (lower(display_name))
    @Query("SELECT u FROM SocialUser u WHERE u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE "
            + "AND u.role = DoAn2026.Common.Enums.UserRole.USER AND u.userId <> :me AND lower(u.displayName) LIKE :pattern ESCAPE '\\' "
            + "ORDER BY lower(u.displayName), u.userId")
    Page<SocialUser> searchActive(@Param("me") String me, @Param("pattern") String pattern, Pageable pageable);

    // Như searchActive nhưng bỏ người đã là bạn (lọc trong SQL để phân trang đúng, bộ lọc "Chưa là bạn bè")
    @Query("SELECT u FROM SocialUser u WHERE u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE "
            + "AND u.role = DoAn2026.Common.Enums.UserRole.USER AND u.userId <> :me AND lower(u.displayName) LIKE :pattern ESCAPE '\\' "
            + "AND NOT EXISTS (SELECT 1 FROM Friendship f WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
            + "AND ((f.userLowId = :me AND f.userHighId = u.userId) OR (f.userHighId = :me AND f.userLowId = u.userId))) "
            + "ORDER BY lower(u.displayName), u.userId")
    Page<SocialUser> searchActiveNonFriends(@Param("me") String me, @Param("pattern") String pattern, Pageable pageable);

    /**
     * Gợi ý kết bạn: người dùng thường đang hoạt động, không phải mình, chưa có quan hệ nào với mình (bạn bè hoặc lời
     * mời đang chờ theo cả hai chiều). Nhiều bạn chung (bạn của myFriendIds) xếp trước, rồi theo tên.
     * myFriendIds không được rỗng (IN ()): không có bạn thì truyền một id không tồn tại.
     */
    @Query(value = "SELECT u FROM SocialUser u WHERE u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE "
            + "AND u.role = DoAn2026.Common.Enums.UserRole.USER AND u.userId <> :me "
            + "AND NOT EXISTS (SELECT 1 FROM Friendship f WHERE (f.userLowId = :me AND f.userHighId = u.userId) "
            + "OR (f.userHighId = :me AND f.userLowId = u.userId)) "
            + "ORDER BY (SELECT count(m) FROM Friendship m WHERE m.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
            + "AND ((m.userLowId = u.userId AND m.userHighId IN :myFriendIds) "
            + "OR (m.userHighId = u.userId AND m.userLowId IN :myFriendIds))) DESC, lower(u.displayName), u.userId",
            countQuery = "SELECT count(u) FROM SocialUser u WHERE u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE "
                    + "AND u.role = DoAn2026.Common.Enums.UserRole.USER AND u.userId <> :me "
                    + "AND NOT EXISTS (SELECT 1 FROM Friendship f WHERE (f.userLowId = :me AND f.userHighId = u.userId) "
                    + "OR (f.userHighId = :me AND f.userLowId = u.userId))")
    Page<SocialUser> findSuggestions(@Param("me") String me, @Param("myFriendIds") Collection<String> myFriendIds,
                                     Pageable pageable);

    // Người nhận thông báo dành cho admin (ví dụ yêu cầu lập CLB)
    @Query("SELECT u.userId FROM SocialUser u WHERE u.role = DoAn2026.Common.Enums.UserRole.ADMIN "
            + "AND u.accountStatus = DoAn2026.Common.Enums.AccountStatus.ACTIVE")
    List<String> findActiveAdminIds();
}
