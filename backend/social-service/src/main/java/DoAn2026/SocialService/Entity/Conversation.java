package DoAn2026.SocialService.Entity;

import DoAn2026.SocialService.Utils.IdPair;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.List;
import org.hibernate.annotations.UuidGenerator;

/**
 * Cuộc trò chuyện 1-1, mỗi cặp đúng một dòng. last_seq tăng dưới khóa dòng (SELECT ... FOR UPDATE)
 * nên không dùng @Version. Số tin chưa đọc của một người = last_seq - read_seq của người đó.
 */
@Entity
@Table(name = "conversations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Conversation {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "user_low_id", nullable = false, updatable = false, length = 36)
    private String userLowId;

    @Column(name = "user_high_id", nullable = false, updatable = false, length = 36)
    private String userHighId;

    @Builder.Default
    @Column(name = "last_seq", nullable = false)
    private long lastSeq = 0;

    @Builder.Default
    @Column(name = "low_read_seq", nullable = false)
    private long lowReadSeq = 0;

    @Builder.Default
    @Column(name = "high_read_seq", nullable = false)
    private long highReadSeq = 0;

    @Column(name = "last_message_id", length = 36)
    private String lastMessageId;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static Conversation between(String a, String b) {
        return Conversation.builder()
                .userLowId(IdPair.low(a, b))
                .userHighId(IdPair.high(a, b))
                .build();
    }

    public List<String> participants() {
        return List.of(userLowId, userHighId);
    }

    public boolean isParticipant(String userId) {
        return userLowId.equals(userId) || userHighId.equals(userId);
    }

    public String otherParticipant(String me) {
        return userLowId.equals(me) ? userHighId : userLowId;
    }

    public long readSeqOf(String userId) {
        return userLowId.equals(userId) ? lowReadSeq : highReadSeq;
    }

    public long unreadCountOf(String userId) {
        return lastSeq - readSeqOf(userId);
    }

    /**
     * Không bao giờ lùi mốc đã đọc (thiết bị khác có thể gửi mốc cũ hơn) và không vượt last_seq.
     *
     * @return true nếu mốc thay đổi
     */
    public boolean markRead(String userId, long seq) {
        long target = Math.min(seq, lastSeq);
        if (target <= readSeqOf(userId)) {
            return false;
        }
        if (userLowId.equals(userId)) {
            lowReadSeq = target;
        } else {
            highReadSeq = target;
        }
        return true;
    }

    // Chỉ gọi khi đang giữ khóa dòng: hai tin gửi cùng lúc không trùng seq
    public long nextSeq() {
        return ++lastSeq;
    }
}
