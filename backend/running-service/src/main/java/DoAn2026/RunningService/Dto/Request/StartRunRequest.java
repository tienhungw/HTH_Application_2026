package DoAn2026.RunningService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import jakarta.validation.constraints.NotNull;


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
@Schema(description = "Bắt đầu chạy theo một tuyến đã gợi ý")
public class StartRunRequest {

    @Schema(format = "uuid", description = "routeId lấy từ kết quả gợi ý tuyến của Route Service")
    @NotNull(message = "{running.validation.route_id_required}")
    @ValidId
    private String routeId;
}
