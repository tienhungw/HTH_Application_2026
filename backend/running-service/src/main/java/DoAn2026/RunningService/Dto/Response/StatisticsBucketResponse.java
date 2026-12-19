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
@Schema(description = "Một ô của biểu đồ thống kê")
public class StatisticsBucketResponse {

    @Schema(description = "yyyy-MM-dd (theo ngày) hoặc yyyy-MM (theo tháng)")
    private String label;

    private double distanceMeters;

    private long runCount;
}
