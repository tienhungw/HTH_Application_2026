package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Notification;
import DoAn2026.SocialService.Enums.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(String recipientId, Pageable pageable);

    Page<Notification> findByRecipientIdAndReadFalseOrderByCreatedAtDesc(String recipientId, Pageable pageable);

    Optional<Notification> findByIdAndRecipientId(Long id, String recipientId);

    long countByRecipientIdAndReadFalse(String recipientId);

    /**
     * Một event Kafka giao lại thì không tạo thông báo lần hai cho cùng người nhận. ON CONFLICT DO NOTHING
     * thay cho bắt exception: lỗi unique trong transaction làm rollback cả lô thông báo.
     * id do database sinh (BIGINT identity), lấy bằng RETURNING.
     *
     * @return id thông báo vừa chèn, null nếu trùng (đã có thông báo của cùng event cho người này)
     */
    @Transactional
    @Query(value = "INSERT INTO notifications (recipient_id, type, actor_id, reference_type, reference_id, "
            + "params, is_read, source_event_id, created_at) "
            + "VALUES (:recipientId, :type, :actorId, :referenceType, :referenceId, "
            + "CAST(:params AS jsonb), FALSE, :sourceEventId, :createdAt) "
            + "ON CONFLICT (source_event_id, recipient_id) WHERE source_event_id IS NOT NULL DO NOTHING "
            + "RETURNING id",
            nativeQuery = true)
    Long insertIgnoringDuplicate(@Param("recipientId") String recipientId,
                                @Param("type") String type,
                                @Param("actorId") String actorId,
                                @Param("referenceType") String referenceType,
                                @Param("referenceId") String referenceId,
                                @Param("params") String paramsJson,
                                @Param("sourceEventId") String sourceEventId,
                                @Param("createdAt") LocalDateTime createdAt);

    @Modifying
    @Query("UPDATE Notification n SET n.read = TRUE, n.readAt = :now WHERE n.recipientId = :recipientId AND n.read = FALSE")
    int markAllRead(@Param("recipientId") String recipientId, @Param("now") LocalDateTime now);

    // Người gửi thu hồi lời mời kết bạn: thông báo chưa đọc của người kia không còn ý nghĩa
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.recipientId = :recipientId AND n.actorId = :actorId "
            + "AND n.type = :type AND n.read = FALSE")
    int deleteUnread(@Param("recipientId") String recipientId, @Param("actorId") String actorId,
                     @Param("type") NotificationType type);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.createdAt < :before")
    int deleteByCreatedAtBefore(@Param("before") LocalDateTime before);

    // Người dùng xóa tài khoản: thông báo của họ không còn ai đọc
    @Modifying
    @Query("DELETE FROM Notification n WHERE n.recipientId = :recipientId")
    int deleteByRecipientId(@Param("recipientId") String recipientId);
}
