package DoAn2026.SocialService.Entity;

import DoAn2026.SocialService.Enums.MessageType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "messages")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Message {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "conversation_id", nullable = false, updatable = false, length = 36)
    private String conversationId;

    @Column(name = "seq", nullable = false, updatable = false)
    private long seq;

    @Column(name = "sender_id", nullable = false, updatable = false, length = 36)
    private String senderId;

    // ID do app sinh: gửi lại khi mạng chập chờn thì nhận lại đúng tin cũ thay vì tạo tin trùng
    @Column(name = "client_message_id", nullable = false, updatable = false, length = 36)
    private String clientMessageId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 10, updatable = false)
    private MessageType type;

    @Column(name = "content", length = 2000)
    private String content;

    @Column(name = "media_url", length = 500)
    private String mediaUrl;

    @Column(name = "media_public_id", length = 255)
    private String mediaPublicId;

    @Column(name = "media_duration_sec")
    private Short mediaDurationSec;

    @Column(name = "route_run_id", length = 36)
    private String routeRunId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "route_snapshot", columnDefinition = "jsonb")
    private RouteSnapshot routeSnapshot;

    @Column(name = "recalled_at")
    private LocalDateTime recalledAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public boolean isRecalled() {
        return recalledAt != null;
    }

    // Xóa nội dung khỏi database (không chỉ ẩn): người thu hồi muốn nội dung biến mất thật
    public void recall(LocalDateTime now) {
        this.recalledAt = now;
        this.content = null;
        this.mediaUrl = null;
        this.mediaPublicId = null;
        this.routeSnapshot = null;
    }
}
