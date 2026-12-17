package DoAn2026.ClubService.Dto.Request;

import DoAn2026.ClubService.Enums.ApprovalAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Duyệt / từ chối (thay các cặp endpoint .../approve và .../reject). REJECT bắt buộc lý do 5-500 ký tự như RejectRequest
 * cũ (kiểm tra bằng ReasonRules, lỗi ở trường reason); APPROVE bỏ qua reason.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Duyệt hoặc từ chối")
public class ApprovalRequest {

    @Schema(description = "APPROVE: duyệt; REJECT: từ chối (bắt buộc lý do)", example = "REJECT")
    @NotNull(message = "{validation.not_null}")
    private ApprovalAction action;

    @Schema(description = "Lý do từ chối, gửi kèm thông báo", example = "Tên câu lạc bộ chưa phù hợp")
    @Size(max = 500, message = "{validation.size.max}")
    private String reason;
}
