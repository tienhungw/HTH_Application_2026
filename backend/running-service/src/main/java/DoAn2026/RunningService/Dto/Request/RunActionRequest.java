package DoAn2026.RunningService.Dto.Request;

import DoAn2026.RunningService.Enums.RunAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Lệnh trên buổi chạy hiện tại: PATCH /api/v1/runs/current (thay 4 API POST .../pause, .../resume, .../finish,
 * .../discard).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Lệnh trên buổi chạy hiện tại")
public class RunActionRequest {

    @Schema(description = "PAUSE tạm dừng, RESUME tiếp tục, FINISH kết thúc và lưu, DISCARD hủy (không lưu lịch sử)",
            example = "PAUSE")
    @NotNull(message = "{validation.not_null}")
    private RunAction action;
}
