package DoAn2026.RunningService.Entity;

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

/**
 * Thời gian chạy từng km (tính lúc kết thúc).
 */
@Entity
@Table(name = "run_splits")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunSplit {

    // Khóa chính số tự tăng; cặp (run_id, km_index) là UNIQUE (V4, trước là khóa ghép)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false, updatable = false, length = 36)
    private String runId;

    @Column(name = "km_index", nullable = false, updatable = false)
    private short kmIndex;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Column(name = "average_heart_rate")
    private Short averageHeartRate;
}
