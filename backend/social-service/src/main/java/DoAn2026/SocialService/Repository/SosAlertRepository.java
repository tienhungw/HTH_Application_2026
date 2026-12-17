package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.SosAlert;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SosAlertRepository extends JpaRepository<SosAlert, String> {

    Optional<SosAlert> findByIdAndUserId(String id, String userId);

    // Khóa dòng khi đóng cảnh báo: bấm "đã an toàn" hai lần liền không gửi hai SMS báo an toàn
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM SosAlert a WHERE a.id = :id AND a.userId = :userId")
    Optional<SosAlert> findByIdAndUserIdForUpdate(@Param("id") String id, @Param("userId") String userId);

    Page<SosAlert> findByUserIdOrderByTriggeredAtDesc(String userId, Pageable pageable);
}
