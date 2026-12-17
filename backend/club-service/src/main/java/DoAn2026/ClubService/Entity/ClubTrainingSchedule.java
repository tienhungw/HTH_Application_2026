package DoAn2026.ClubService.Entity;

import DoAn2026.Common.Entity.AuditableEntity;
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

import java.time.LocalTime;

/**
 * Buổi tập chung lặp lại hằng tuần. dayOfWeek theo ISO-8601 (1 = Thứ Hai ... 7 = Chủ Nhật, khớp java.time.DayOfWeek);
 * startTime là giờ Việt Nam.
 */
@Entity
@Table(name = "club_training_schedules")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClubTrainingSchedule extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "club_id", nullable = false, updatable = false, length = 36)
    private String clubId;

    @Column(name = "title", nullable = false, length = 100)
    private String title;

    @Column(name = "day_of_week", nullable = false)
    private short dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "duration_minutes", nullable = false)
    private short durationMinutes;

    @Column(name = "location_name", nullable = false, length = 200)
    private String locationName;

    @Column(name = "latitude")
    private Double latitude;

    @Column(name = "longitude")
    private Double longitude;

    @Column(name = "note", length = 500)
    private String note;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_by", nullable = false, updatable = false, length = 36)
    private String createdBy;
}
