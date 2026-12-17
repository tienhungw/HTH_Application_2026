package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.MonthlyCountResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê phản hồi/báo cáo cho trang quản trị")
public class ReportStatisticsResponse {

    private long total;
    @Schema(description = "Luôn đủ 4 trạng thái, trạng thái không có báo cáo = 0")
    private Map<String, Long> byStatus;

    @Schema(description = "Luôn đủ 5 loại, loại không có báo cáo = 0")
    private Map<String, Long> byType;

    @Schema(description = "12 tháng gần nhất (giờ Việt Nam), cũ -> mới, tháng trống = 0")
    private List<MonthlyCountResponse> byMonth;
}
