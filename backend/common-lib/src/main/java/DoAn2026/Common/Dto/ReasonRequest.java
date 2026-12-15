package DoAn2026.Common.Dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Body của thao tác bắt buộc lý do (lưu vết, gửi kèm thông báo), dùng ở nhiều service.
 * Lý do được bỏ khoảng trắng đầu cuối trước khi kiểm tra độ dài.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Lý do của thao tác (bắt buộc để lưu vết)")
public class ReasonRequest {

    @Schema(description = "Lý do", example = "Vi phạm quy định sử dụng")
    @NotBlank(message = "{validation.not_blank}")
    @Size(min = 5, max = 500, message = "{validation.size}")
    private String reason;

    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.trim();
    }
}
