package DoAn2026.ClubService.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * Buổi chạy thành viên tự chia sẻ lên CLB (tab "Hoạt động", "Xếp hạng"). Số liệu và đường đi là bản chụp lúc chia sẻ.
 */
@Entity
@Table(name = "club_activities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Column(name = "run_id", nullable = false, updatable = false, length = 36)
    private String runId;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "distance_meters", nullable = false, updatable = false)
    private long distanceMeters;

    @Column(name = "duration_seconds", nullable = false, updatable = false)
    private long durationSeconds;

    @Column(name = "average_pace_seconds_per_km", updatable = false)
    private Integer averagePaceSecondsPerKm;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "polyline", updatable = false, columnDefinition = "text")
    private String polyline;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
