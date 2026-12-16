package DoAn2026.AuthService.Dto.Request;

import DoAn2026.Common.Validator.StrongPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
@Schema(description = "Đặt mật khẩu mới bằng reset token")
public class ResetPasswordRequest {

    @Schema(description = "Reset token nhận được sau khi xác thực OTP")
    @NotBlank(message = "{validation.required}")
    @Size(max = 100, message = "{validation.size.max}")
    private String resetToken;

    @Schema(description = "Mật khẩu mới", example = "NewPassword123")
    @NotBlank(message = "{validation.required}")
    @StrongPassword
    private String newPassword;

    @Schema(description = "Nhập lại mật khẩu mới", example = "NewPassword123")
    @NotBlank(message = "{validation.required}")
    private String confirmNewPassword;
}
