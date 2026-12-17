package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Message;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, String> {

    // Phân trang theo seq (con trỏ), dùng index ix_messages_conversation_seq; không dùng OFFSET
    List<Message> findByConversationIdAndSeqLessThanOrderBySeqDesc(String conversationId, long beforeSeq, Pageable pageable);

    Optional<Message> findBySenderIdAndClientMessageId(String senderId, String clientMessageId);

    Optional<Message> findByIdAndConversationId(String id, String conversationId);

    // Khóa dòng khi thu hồi: hai request thu hồi cùng lúc không cùng vượt qua kiểm tra "đã thu hồi"
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Message m WHERE m.id = :id")
    Optional<Message> findByIdForUpdate(@Param("id") String id);
}
