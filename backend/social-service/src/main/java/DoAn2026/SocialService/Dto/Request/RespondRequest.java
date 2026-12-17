package DoAn2026.SocialService.Dto.Request;

import DoAn2026.SocialService.Enums.RespondAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Chấp nhận hoặc từ chối lời mời (kết bạn, chạy cùng). Thay các cặp endpoint .../accept và .../decline.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Trả lời lời mời")
public class RespondRequest {

    @Schema(description = "ACCEPT: chấp nhận; DECLINE: từ chối", example = "ACCEPT")
    @NotNull(message = "{validation.not_null}")
    private RespondAction action;
}
