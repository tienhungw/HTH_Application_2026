package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.RespondAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Chấp nhận hoặc từ chối lời mời vào CLB (thay POST .../accept và .../decline).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Trả lời lời mời")
public class RespondRequest {

    @Schema(description = "ACCEPT: vào CLB; DECLINE: từ chối", example = "ACCEPT")
    @NotNull(message = "{validation.not_null}")
    private RespondAction action;
}
