package DoAn2026.RunningService.Dto.Response;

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
@Schema(description = "Biểu đồ nhịp tim của buổi chạy")
public class HeartRateSeriesResponse {

    @Schema(description = "Ngưỡng cảnh báo của buổi chạy")
    private int threshold;

    private Integer average;

    private Integer max;

    @Schema(description = "Rút gọn tối đa 600 điểm (trung bình theo nhóm thời gian)")
    private List<HeartRateSampleResponse> samples;

    private List<HeartRateAlertSummary> alerts;
}
