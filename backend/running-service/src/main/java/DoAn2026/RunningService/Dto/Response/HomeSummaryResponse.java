package DoAn2026.RunningService.Dto.Response;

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
@Schema(description = "Trang chủ: tổng thành tích và lần chạy gần nhất")
public class HomeSummaryResponse {

    private double totalDistanceMeters;

    private long totalRuns;

    @Schema(description = "Tuần bắt đầu Thứ Hai, giờ Việt Nam")
    private double thisWeekDistanceMeters;

    @Schema(description = "Null nếu chưa có buổi chạy tính thành tích")
    private LastRunResponse lastRun;
}
