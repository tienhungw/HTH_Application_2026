package DoAn2026.SocialService.Entity;

import DoAn2026.SocialService.Enums.NotificationType;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Thông báo trong app (icon chuông). Chỉ lưu type + params, không lưu câu đã dịch: tiêu đề và nội dung
 * dịch lúc trả API theo Accept-Language. Id sinh trong code vì bản ghi được INSERT ... ON CONFLICT DO NOTHING.
 */
@Entity
@Table(name = "notifications")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notification {

    // BIGINT identity: thông báo được chèn bằng câu lệnh gốc (NotificationRepository.insertIgnoringDuplicate) lấy id
    // bằng RETURNING; @GeneratedValue để Hibernate biết cột do database sinh
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false, updatable = false, length = 36)
    private String recipientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 40, updatable = false)
    private NotificationType type;

    @Column(name = "actor_id", updatable = false, length = 36)
    private String actorId;

    @Column(name = "reference_type", length = 30, updatable = false)
    private String referenceType;

    @Column(name = "reference_id", length = 64, updatable = false)
    private String referenceId;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "params", nullable = false, columnDefinition = "jsonb")
    private Map<String, String> params = new HashMap<>();

    @Column(name = "is_read", nullable = false)
    private boolean read;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "source_event_id", length = 64, updatable = false)
    private String sourceEventId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void markRead(LocalDateTime now) {
        if (!read) {
            this.read = true;
            this.readAt = now;
        }
    }
}
