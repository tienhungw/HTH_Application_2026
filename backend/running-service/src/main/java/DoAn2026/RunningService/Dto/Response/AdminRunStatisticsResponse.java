package DoAn2026.RunningService.Dto.Response;

import java.util.List;
import java.util.Map;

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
@Schema(description = "Thống kê toàn hệ thống cho admin")
public class AdminRunStatisticsResponse {

    @Schema(description = "Buổi đã kết thúc")
    private long totalRuns;

    private long countedRuns;

    private double totalDistanceMeters;

    private long activeRunsNow;

    private Map<String, Long> finishReasons;

    private List<StatisticsBucketResponse> runsLast30Days;

    private long heartRateAlertsLast30Days;

    @Schema(description = "OPEN: cảnh báo đang mở")
    private Map<String, Long> alertOutcomesLast30Days;

    private long sosLast30Days;

    private Map<String, Long> sosSourcesLast30Days;

    private Double averageRating;

    @Schema(description = "Đủ 1–5")
    private Map<Integer, Long> ratingDistribution;
    // Chống gian lận: số buổi bị gắn cờ trong 30 ngày qua, tổng và theo lý do (một buổi có thể nhiều lý do)
    private long flaggedRunsLast30Days;
    private Map<String, Long> flaggedRunsByReasonLast30Days;
}
