package DoAn2026.SocialService.Entity;

import DoAn2026.SocialService.Enums.SosChannel;
import DoAn2026.SocialService.Enums.SosDeliveryStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Kết quả gửi một kênh tới một người nhận (SMS tới liên hệ khẩn cấp, push tới bạn bè).
 * recipient là số điện thoại đã che hoặc userId: không lưu số đầy đủ của liên hệ.
 */
@Entity
@Table(name = "sos_deliveries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SosDelivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "alert_id", nullable = false)
    private SosAlert alert;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 10)
    private SosChannel channel;

    @Column(name = "recipient", nullable = false, length = 100)
    private String recipient;

    // Tin báo "đã an toàn" gửi khi cảnh báo được đóng
    @Column(name = "is_follow_up", nullable = false)
    private boolean followUp;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private SosDeliveryStatus status;

    @Column(name = "provider_message_id", length = 100)
    private String providerMessageId;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
