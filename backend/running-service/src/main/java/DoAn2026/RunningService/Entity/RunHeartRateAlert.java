package DoAn2026.RunningService.Entity;

import DoAn2026.RunningService.Enums.AlertOutcome;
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

import java.time.LocalDateTime;

/**
 * Một lần cảnh báo nhịp tim cao. Đóng bằng UPDATE có điều kiện (outcome IS NULL) nên bấm "Tắt" và job hết hạn
 * chạy đồng thời thì chỉ một bên thắng.
 */
@Entity
@Table(name = "run_heart_rate_alerts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunHeartRateAlert {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "run_id", nullable = false, length = 36)
    private String runId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "attempt", nullable = false)
    private short attempt;

    @Column(name = "heart_rate", nullable = false)
    private short heartRate;

    @Column(name = "threshold", nullable = false)
    private short threshold;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "deadline_at", nullable = false)
    private LocalDateTime deadlineAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", length = 15)
    private AlertOutcome outcome;
}
