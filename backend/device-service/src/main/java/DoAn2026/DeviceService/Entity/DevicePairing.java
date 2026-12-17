package DoAn2026.DeviceService.Entity;

import DoAn2026.DeviceService.Enums.PairingEndReason;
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

import java.time.LocalDateTime;

/**
 * Một lần ghép thiết bị với một tài khoản. Đang hoạt động khi unpairedAt = null.
 */
@Entity
@Table(name = "device_pairings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DevicePairing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "device_id", nullable = false, updatable = false, length = 36)
    private String deviceId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Column(name = "paired_at", nullable = false, updatable = false)
    private LocalDateTime pairedAt;

    @Column(name = "unpaired_at")
    private LocalDateTime unpairedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "unpaired_reason", length = 30)
    private PairingEndReason unpairedReason;

    public boolean isActive() {
        return unpairedAt == null;
    }

    public void end(PairingEndReason reason, LocalDateTime now) {
        this.unpairedAt = now;
        this.unpairedReason = reason;
    }
}
