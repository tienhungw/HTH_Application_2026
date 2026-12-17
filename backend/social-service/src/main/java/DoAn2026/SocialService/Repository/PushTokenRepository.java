package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.PushToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PushTokenRepository extends JpaRepository<PushToken, Long> {

    Optional<PushToken> findByToken(String token);

    List<PushToken> findByUserIdIn(Collection<String> userIds);

    // Cũ nhất trước: vượt giới hạn số thiết bị thì xóa token lâu không dùng
    List<PushToken> findByUserIdOrderByLastUsedAtAsc(String userId);

    // Expo báo DeviceNotRegistered: app đã gỡ hoặc token hết hạn. Gọi từ thread push (không có transaction sẵn)
    @Transactional
    @Modifying
    @Query("DELETE FROM PushToken t WHERE t.token IN :tokens")
    int deleteByTokenIn(@Param("tokens") Collection<String> tokens);

    @Modifying
    @Query("DELETE FROM PushToken t WHERE t.userId = :userId")
    int deleteByUserId(@Param("userId") String userId);

    // Đổi phiên đăng nhập: bỏ token đăng ký/dùng trước thời điểm đổi (thuộc phiên cũ)
    @Modifying
    @Query("DELETE FROM PushToken t WHERE t.userId = :userId AND t.lastUsedAt < :before")
    int deleteByUserIdAndLastUsedAtBefore(@Param("userId") String userId, @Param("before") LocalDateTime before);
}
