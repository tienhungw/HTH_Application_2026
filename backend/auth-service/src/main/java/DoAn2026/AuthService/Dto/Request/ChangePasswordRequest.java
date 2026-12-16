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
@Schema(description = "Đổi mật khẩu khi đang đăng nhập")
public class ChangePasswordRequest {

    // Không áp quy tắc mật khẩu mạnh để người dùng có mật khẩu cũ (theo quy tắc trước đây) vẫn đổi được
    // Bắt buộc khi tài khoản đã có mật khẩu (service kiểm tra); bỏ trống khi đặt mật khẩu lần đầu (hasPassword = false)
    @Schema(description = "Mật khẩu hiện tại. Bỏ trống khi tài khoản tạo từ Google/Facebook đặt mật khẩu lần đầu",
            example = "Password123")
    @Size(max = 64, message = "{validation.size.max}")
    private String currentPassword;

    @Schema(description = "Mật khẩu mới", example = "NewPassword123")
    @NotBlank(message = "{validation.required}")
    @StrongPassword
    private String newPassword;

    @Schema(description = "Nhập lại mật khẩu mới", example = "NewPassword123")
    @NotBlank(message = "{validation.required}")
    private String confirmNewPassword;
}
