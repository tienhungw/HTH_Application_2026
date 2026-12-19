package DoAn2026.RunningService.Entity;

import DoAn2026.RunningService.Enums.PointRejectReason;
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
 * Mọi bản tin cảm biến của buổi chạy (kể cả điểm bị loại) để kiểm tra lại cách tính sau này.
 */
@Entity
@Table(name = "run_track_points")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunTrackPoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, length = 36)
    private String runId;

    @Column(name = "segment_index", nullable = false)
    private int segmentIndex;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @Column(name = "received_at", nullable = false)
    private LocalDateTime receivedAt;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "heart_rate")
    private Short heartRate;

    @Column(name = "accepted", nullable = false)
    private boolean accepted;

    @Enumerated(EnumType.STRING)
    @Column(name = "reject_reason", length = 12)
    private PointRejectReason rejectReason;

    @Builder.Default
    @Column(name = "segment_distance_m", nullable = false)
    private double segmentDistanceM = 0;

    @Column(name = "segment_speed_kmh")
    private Double segmentSpeedKmh;

    @Column(name = "cumulative_m", nullable = false)
    private double cumulativeM;
}
