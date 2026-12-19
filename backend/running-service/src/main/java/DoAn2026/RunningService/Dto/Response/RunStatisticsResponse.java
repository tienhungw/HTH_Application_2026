package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.StatisticsPeriod;

import java.time.LocalDateTime;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê cá nhân theo tuần, tháng, năm hoặc toàn bộ (chỉ buổi tính thành tích)")
public class RunStatisticsResponse {

    private StatisticsPeriod period;

    private LocalDateTime from;

    @Schema(description = "Không bao gồm")
    private LocalDateTime to;

    private long runCount;

    private double distanceMeters;

    private long activeDurationSeconds;

    private double calories;

    private Double averageSpeedKmh;

    @Schema(description = "Buổi ≥ 1 km có nhịp độ tốt nhất")
    private Integer bestPaceSecondsPerKm;

    private double longestRunMeters;

    @Schema(description = "Đủ mọi ô kể cả ô trống")
    private List<StatisticsBucketResponse> buckets;
}
