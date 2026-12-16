package DoAn2026.DeviceService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Running Service giữ thiết bị cho buổi chạy runId của userId.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InternalSessionRequest {

    @NotNull(message = "{validation.not_null}")
    @Schema(format = "uuid")
    @ValidId
    private String userId;

    @NotNull(message = "{validation.not_null}")
    @Schema(format = "uuid")
    @ValidId
    private String runId;
}
