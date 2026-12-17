package DoAn2026.SocialService.Entity;

import DoAn2026.SocialService.Enums.FriendshipStatus;
import DoAn2026.SocialService.Utils.IdPair;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Mỗi cặp người dùng đúng một dòng (user_low_id &lt; user_high_id), cả lời mời lẫn quan hệ bạn bè.
 * Lưu id thô, không map quan hệ tới SocialUser để không tải thừa; tên/avatar lấy riêng bằng một truy vấn IN.
 */
@Entity
@Table(name = "friendships")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Friendship {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_low_id", nullable = false, updatable = false, length = 36)
    private String userLowId;

    @Column(name = "user_high_id", nullable = false, updatable = false, length = 36)
    private String userHighId;

    @Column(name = "requester_id", nullable = false, updatable = false, length = 36)
    private String requesterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private FriendshipStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    public static Friendship request(String from, String to) {
        return Friendship.builder()
                .userLowId(IdPair.low(from, to))
                .userHighId(IdPair.high(from, to))
                .requesterId(from)
                .status(FriendshipStatus.PENDING)
                .build();
    }

    public String otherUserOf(String me) {
        return me.equals(userLowId) ? userHighId : userLowId;
    }

    public boolean isRequestedBy(String me) {
        return requesterId.equals(me);
    }

    public boolean isAccepted() {
        return status == FriendshipStatus.ACCEPTED;
    }

    public void accept(LocalDateTime now) {
        this.status = FriendshipStatus.ACCEPTED;
        this.acceptedAt = now;
    }
}
