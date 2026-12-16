package DoAn2026.DeviceService.Entity;

import DoAn2026.DeviceService.Enums.DeviceHistoryEventType;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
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
 * Lịch sử ghép nối và kết nối. Chỉ ghi khi có thay đổi, không ghi mỗi bản tin.
 */
@Entity
@Table(name = "device_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DeviceHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "device_id", nullable = false)
    private Device device;

    // Chủ thiết bị tại thời điểm xảy ra: người dùng chỉ xem được bản ghi của chính mình
    @Column(name = "user_id", length = 36)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30)
    private DeviceHistoryEventType eventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 30)
    private DeviceHistoryReason reason;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "performed_by", length = 36)
    private String performedBy;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public static DeviceHistory of(Device device, String userId, DeviceHistoryEventType eventType,
                                   DeviceHistoryReason reason, String note, String performedBy) {
        return DeviceHistory.builder()
                .device(device)
                .userId(userId)
                .eventType(eventType)
                .reason(reason)
                .note(note)
                .performedBy(performedBy)
                .build();
    }
}
