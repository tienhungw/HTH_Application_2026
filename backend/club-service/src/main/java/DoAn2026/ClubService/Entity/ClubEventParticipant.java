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
 * Một người tham gia một sự kiện, kèm thành tích cộng dồn để xếp hạng không phải tính lại từ từng buổi chạy.
 */
@Entity
@Table(name = "club_event_participants")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubEventParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", nullable = false, updatable = false, length = 36)
    private String eventId;

    @Column(name = "user_id", nullable = false, updatable = false, length = 36)
    private String userId;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Builder.Default
    @Column(name = "total_distance_meters", nullable = false)
    private long totalDistanceMeters = 0;

    @Builder.Default
    @Column(name = "total_duration_seconds", nullable = false)
    private long totalDurationSeconds = 0;

    @Builder.Default
    @Column(name = "run_count", nullable = false)
    private int runCount = 0;

    @Column(name = "best_time_seconds")
    private Integer bestTimeSeconds;

    @Column(name = "best_time_run_id", length = 36)
    private String bestTimeRunId;

    // Thời điểm đạt thành tích hiện tại: cùng thành tích thì ai đạt trước xếp trên
    @Column(name = "achieved_at")
    private LocalDateTime achievedAt;
}
