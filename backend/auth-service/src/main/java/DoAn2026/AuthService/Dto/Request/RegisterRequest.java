package DoAn2026.AuthService.Dto.Request;

import DoAn2026.Common.Validator.StrongPassword;
import DoAn2026.Common.Validator.VietnamPhone;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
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
@Schema(description = "Thông tin đăng ký tài khoản mới")
public class RegisterRequest {

    @Schema(description = "Email, dùng để nhận OTP và đăng nhập", example = "nguyenvana@gmail.com")
    @NotBlank(message = "{validation.required}")
    @Email(message = "{validation.email.invalid}")
    @Size(max = 255, message = "{validation.size.max}")
    private String email;

    @Schema(description = "Số điện thoại Việt Nam (0xxx, 84xxx hoặc +84xxx)", example = "0912345678")
    @NotBlank(message = "{validation.required}")
    @VietnamPhone
    private String phoneNumber;

    @Schema(description = "Tên hiển thị, được chuyển sang User Service", example = "Nguyễn Văn A")
    @NotBlank(message = "{validation.required}")
    @Size(min = 2, max = 100, message = "{validation.size}")
    private String displayName;

    @Schema(description = "Mật khẩu 8-64 ký tự, có chữ hoa, chữ thường và chữ số", example = "Password123")
    @NotBlank(message = "{validation.required}")
    @StrongPassword
    private String password;

    @Schema(description = "Nhập lại mật khẩu", example = "Password123")
    @NotBlank(message = "{validation.required}")
    private String confirmPassword;
}
