package DoAn2026.SocialService.Repository;

import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Utils.IdPair;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, String> {

    Optional<Conversation> findByUserLowIdAndUserHighId(String userLowId, String userHighId);

    default Optional<Conversation> findPair(String a, String b) {
        return findByUserLowIdAndUserHighId(IdPair.low(a, b), IdPair.high(a, b));
    }

    // Khóa dòng khi gửi tin: hai tin gửi cùng lúc lần lượt lấy seq, không trùng
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Conversation c WHERE c.id = :id")
    Optional<Conversation> findByIdForUpdate(@Param("id") String id);

    // Chỉ cuộc trò chuyện đã có tin, mới nhất trước
    @Query("SELECT c FROM Conversation c WHERE (c.userLowId = :me OR c.userHighId = :me) "
            + "AND c.lastMessageAt IS NOT NULL ORDER BY c.lastMessageAt DESC, c.id")
    Page<Conversation> findInbox(@Param("me") String me, Pageable pageable);

    // Số cuộc trò chuyện có tin chưa đọc (badge trên tab chat)
    @Query("SELECT count(c) FROM Conversation c WHERE (c.userLowId = :me AND c.lastSeq > c.lowReadSeq) "
            + "OR (c.userHighId = :me AND c.lastSeq > c.highReadSeq)")
    long countWithUnread(@Param("me") String me);

    // Tổng tin chưa đọc của me ở mọi cuộc trò chuyện, một câu SQL
    @Query("SELECT COALESCE(SUM(CASE WHEN c.userLowId = :me THEN c.lastSeq - c.lowReadSeq "
            + "ELSE c.lastSeq - c.highReadSeq END), 0) FROM Conversation c "
            + "WHERE c.userLowId = :me OR c.userHighId = :me")
    long sumUnreadMessages(@Param("me") String me);
}
