package DoAn2026.RunningService.Dto.Response;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Schema(description = "Chi tiết buổi chạy: tóm tắt, tuyến, đường đã chạy, thời gian từng km, dòng thời gian trạng thái")
public class RunDetailResponse extends RunSummaryResponse {

    @Schema(description = "GeoJSON LineString của tuyến")
    private Map<String, Object> routeGeometry;

    @Schema(description = "GeoJSON LineString đường đã chạy, null nếu không có GPS")
    private Map<String, Object> trackGeometry;

    private List<SplitResponse> splits;

    private List<StatusLogResponse> statusTimeline;

    @Schema(description = "Đánh giá của tôi, null nếu chưa đánh giá")
    private RunRatingResponse rating;
}
