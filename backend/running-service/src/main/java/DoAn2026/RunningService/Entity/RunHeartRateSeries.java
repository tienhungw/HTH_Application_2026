package DoAn2026.RunningService.Entity;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.RunningService.Enums.TrackSource;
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
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuỗi nhịp tim rút gọn của một buổi chạy đã kết thúc: trung bình theo khoảng sampleIntervalS, mỗi mẫu
 * [giây kể từ lúc bắt đầu, bpm]. Biểu đồ nhịp tim đọc bảng này (điểm chi tiết bị xóa sau retention).
 */
@Entity
@Table(name = "run_heart_rate_series")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunHeartRateSeries {

    @Id
    @Column(name = "run_id", length = 36)
    private String runId;

    @Column(name = "sample_interval_s", nullable = false)
    private short sampleIntervalS;

    @Builder.Default
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "samples", nullable = false, columnDefinition = "jsonb")
    private List<long[]> samples = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 10)
    private TrackSource source;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = TimeUtils.now();
}
