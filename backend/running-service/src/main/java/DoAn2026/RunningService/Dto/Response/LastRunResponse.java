package DoAn2026.RunningService.Dto.Response;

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
@Schema(description = "Lần chạy gần nhất ở trang chủ")
public class LastRunResponse extends RunSummaryResponse {

    @Schema(description = "GeoJSON LineString rút gọn tối đa 200 điểm để vẽ bản đồ nhỏ")
    private Map<String, Object> trackPreview;
}
