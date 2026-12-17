package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Friendship;
import DoAn2026.SocialService.Utils.IdPair;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FriendshipRepository extends JpaRepository<Friendship, Long> {

    Optional<Friendship> findByUserLowIdAndUserHighId(String userLowId, String userHighId);

    // Dòng của cặp (a, b) không phụ thuộc thứ tự truyền vào
    default Optional<Friendship> findPair(String a, String b) {
        return findByUserLowIdAndUserHighId(IdPair.low(a, b), IdPair.high(a, b));
    }

    default boolean areFriends(String a, String b) {
        return findPair(a, b).map(Friendship::isAccepted).orElse(false);
    }

    /**
     * Bạn bè của me, lọc và sắp theo tên người kia. Chỉ trả Friendship; tên/avatar lấy riêng bằng một truy vấn IN.
     */
    @Query(value = "SELECT f FROM Friendship f, SocialUser u "
            + "WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
            + "AND (f.userLowId = :me OR f.userHighId = :me) "
            + "AND u.userId = CASE WHEN f.userLowId = :me THEN f.userHighId ELSE f.userLowId END "
            + "AND lower(u.displayName) LIKE :pattern ESCAPE '\\' "
            + "ORDER BY lower(u.displayName), u.userId",
            countQuery = "SELECT count(f) FROM Friendship f, SocialUser u "
                    + "WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
                    + "AND (f.userLowId = :me OR f.userHighId = :me) "
                    + "AND u.userId = CASE WHEN f.userLowId = :me THEN f.userHighId ELSE f.userLowId END "
                    + "AND lower(u.displayName) LIKE :pattern ESCAPE '\\'")
    Page<Friendship> findFriends(@Param("me") String me, @Param("pattern") String pattern, Pageable pageable);

    // Lời mời người khác gửi cho me
    @Query("SELECT f FROM Friendship f WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.PENDING "
            + "AND (f.userLowId = :me OR f.userHighId = :me) AND f.requesterId <> :me ORDER BY f.createdAt DESC")
    Page<Friendship> findReceivedRequests(@Param("me") String me, Pageable pageable);

    @Query("SELECT f FROM Friendship f WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.PENDING "
            + "AND f.requesterId = :me ORDER BY f.createdAt DESC")
    Page<Friendship> findSentRequests(@Param("me") String me, Pageable pageable);

    @Query("SELECT count(f) FROM Friendship f WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
            + "AND (f.userLowId = :userId OR f.userHighId = :userId)")
    long countFriends(@Param("userId") String userId);

    @Query("SELECT count(f) FROM Friendship f WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.PENDING "
            + "AND f.requesterId = :userId")
    long countPendingSent(@Param("userId") String userId);

    // Cho SOS và API nội bộ
    @Query("SELECT CASE WHEN f.userLowId = :userId THEN f.userHighId ELSE f.userLowId END FROM Friendship f "
            + "WHERE f.status = DoAn2026.SocialService.Enums.FriendshipStatus.ACCEPTED "
            + "AND (f.userLowId = :userId OR f.userHighId = :userId)")
    List<String> findFriendIds(@Param("userId") String userId);

    // Quan hệ của me với cả một trang người dùng trong một truy vấn
    @Query("SELECT f FROM Friendship f WHERE (f.userLowId = :me AND f.userHighId IN :others) "
            + "OR (f.userHighId = :me AND f.userLowId IN :others)")
    List<Friendship> findAllBetween(@Param("me") String me, @Param("others") Collection<String> others);

    @Modifying
    @Query("DELETE FROM Friendship f WHERE f.userLowId = :userId OR f.userHighId = :userId")
    int deleteAllByUser(@Param("userId") String userId);
}
