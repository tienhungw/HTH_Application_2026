package DoAn2026.UserService.Repository;

import DoAn2026.UserService.Entity.EmergencyContact;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EmergencyContactRepository extends JpaRepository<EmergencyContact, Long> {

    List<EmergencyContact> findByUserProfileUserIdOrderByIsDefaultDescCreatedAtAsc(String userId);

    // Luôn tìm kèm chủ sở hữu: người dùng không thể sửa/xóa liên hệ của người khác dù đoán được id
    Optional<EmergencyContact> findByIdAndUserProfileUserId(Long id, String userId);

    Optional<EmergencyContact> findByUserProfileUserIdAndIsDefaultTrue(String userId);

    long countByUserProfileUserId(String userId);

    boolean existsByUserProfileUserIdAndPhoneNumber(String userId, String phone);

    boolean existsByUserProfileUserIdAndPhoneNumberAndIdNot(String userId, String phone, Long id);

    /**
     * Bỏ mặc định cũ. Phải chạy (và flush) trước khi đặt liên hệ mới làm mặc định, vì unique index
     * ux_contacts_one_default được PostgreSQL kiểm tra ngay sau từng câu lệnh.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE EmergencyContact c SET c.isDefault = false WHERE c.userProfile.userId = :userId AND c.isDefault = true")
    int clearDefault(@Param("userId") String userId);
}
