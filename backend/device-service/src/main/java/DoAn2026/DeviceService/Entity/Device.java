package DoAn2026.DeviceService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDateTime;
import org.hibernate.annotations.UuidGenerator;

/**
 * @DynamicUpdate: connection_status / last_seen_at được cập nhật bằng câu UPDATE riêng ở luồng MQTT.
 * Chỉ ghi cột thay đổi để thao tác ghép nối, vô hiệu... không ghi đè trạng thái kết nối vừa cập nhật.
 */
@Entity
@Table(name = "devices")
@DynamicUpdate
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Device extends AuditableEntity {

    @Id
    @UuidGenerator
    @Column(length = 36)
    private String id;

    @Column(name = "device_code", nullable = false, length = 32, unique = true, updatable = false)
    private String deviceCode;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "model", nullable = false, length = 50)
    private String model;

    @Column(name = "firmware_version", length = 30)
    private String firmwareVersion;

    // HMAC-SHA512 của deviceCode, chỉ dùng để xác nhận khi ghép nối; không bao giờ trả ra API
    @Column(name = "device_code_hash", nullable = false, length = 128, updatable = false)
    private String deviceCodeHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "lifecycle_status", nullable = false, length = 15)
    private DeviceLifecycleStatus lifecycleStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_status", nullable = false, length = 10)
    private DeviceConnectionStatus connectionStatus;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "created_by", nullable = false, updatable = false, length = 36)
    private String createdBy;

    // Hai người cùng nhận một thiết bị: người ghi sau bị từ chối thay vì ghi đè
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // Phiên sử dụng: người đang dùng thiết bị (giữ cho một buổi chạy). Bản tin cảm biến thuộc về người này
    @Column(name = "active_user_id", length = 36)
    private String activeUserId;

    @Column(name = "active_run_id", length = 36)
    private String activeRunId;

    @Column(name = "session_started_at")
    private LocalDateTime sessionStartedAt;

    // Phiên gần nhất đã kết thúc: người đó còn xem được số đo trong app.device.latest-grace
    @Column(name = "last_session_user_id", length = 36)
    private String lastSessionUserId;

    @Column(name = "last_session_ended_at")
    private LocalDateTime lastSessionEndedAt;

    /**
     * Có ít nhất một ghép thì PAIRED. Thiết bị bị vô hiệu hóa không ghép được.
     */
    public void markPaired() {
        if (lifecycleStatus == DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_DISABLED);
        }
        this.lifecycleStatus = DeviceLifecycleStatus.PAIRED;
    }

    // Gọi sau khi gỡ ghép: không còn ghép nào thì trở về AVAILABLE
    public void markUnpaired(long remainingPairings) {
        if (lifecycleStatus == DeviceLifecycleStatus.PAIRED && remainingPairings == 0) {
            this.lifecycleStatus = DeviceLifecycleStatus.AVAILABLE;
        }
    }

    /**
     * Ngừng sử dụng. Các ghép do service gỡ trước khi gọi (như bản cũ gỡ chủ khi vô hiệu hóa).
     */
    public void disable() {
        if (lifecycleStatus == DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_ALREADY_DISABLED);
        }
        this.lifecycleStatus = DeviceLifecycleStatus.DISABLED;
    }

    public void enable() {
        if (lifecycleStatus != DeviceLifecycleStatus.DISABLED) {
            throw new AppException(DeviceErrorCode.DEVICE_NOT_DISABLED);
        }
        this.lifecycleStatus = DeviceLifecycleStatus.AVAILABLE;
    }

    public boolean hasActiveSession() {
        return activeUserId != null;
    }

    public boolean isInUseBy(String userId) {
        return activeUserId != null && activeUserId.equals(userId);
    }

    public boolean isInUseByAnotherAccount(String userId) {
        return activeUserId != null && !activeUserId.equals(userId);
    }

    public void startSession(String userId, String runId, LocalDateTime now) {
        this.activeUserId = userId;
        this.activeRunId = runId;
        this.sessionStartedAt = now;
    }

    /**
     * @return người vừa dùng (null nếu không có phiên)
     */
    public String endSession(LocalDateTime now) {
        String previous = activeUserId;
        if (previous != null) {
            this.lastSessionUserId = previous;
            this.lastSessionEndedAt = now;
        }
        this.activeUserId = null;
        this.activeRunId = null;
        this.sessionStartedAt = null;
        return previous;
    }
}
