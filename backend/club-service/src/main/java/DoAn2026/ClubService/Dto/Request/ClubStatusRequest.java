package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ClubStatusAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Tạm khóa / mở khóa CLB (thay PATCH .../suspend với ReasonRequest và .../reactivate với lý do tùy chọn).
 * SUSPEND: lý do bắt buộc 5-500 ký tự (ReasonRules); REACTIVATE: lý do tùy chọn, chỉ để ghi nhận như trước.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Tạm khóa hoặc mở khóa CLB")
public class ClubStatusRequest {

    @Schema(description = "SUSPEND: tạm khóa (bắt buộc lý do); REACTIVATE: mở khóa", example = "SUSPEND")
    @NotNull(message = "{validation.not_null}")
    private ClubStatusAction action;

    @Schema(example = "Câu lạc bộ đăng nội dung không phù hợp")
    @Size(max = 500, message = "{validation.size.max}")
    private String reason;
}
