package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunStatus;

import java.time.LocalDateTime;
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
@Schema(description = "Buổi chạy đang diễn ra: tuyến, số liệu hiện tại và đường đã chạy")
public class RunSessionResponse {

    @Schema(format = "uuid")
    private String id;

    private RunStatus status;

    @Schema(format = "uuid")
    private String routeId;

    private RouteType routeType;

    private int routeDistanceMeters;

    @Schema(description = "GeoJSON LineString của tuyến")
    private Map<String, Object> routeGeometry;

    private LatLng routeEnd;

    private LocalDateTime startedAt;

    private LiveRunUpdate live;

    @Schema(description = "Đường đã chạy (điểm được chấp nhận), rút gọn tối đa 2 000 điểm")
    private List<LatLng> track;
}
