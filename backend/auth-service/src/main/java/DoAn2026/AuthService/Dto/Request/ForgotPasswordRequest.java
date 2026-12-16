package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Validator.ValidIdentifier;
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
@Schema(description = "Yêu cầu đặt lại mật khẩu")
public class ForgotPasswordRequest {

    @Schema(description = "Email hoặc số điện thoại; OTP luôn gửi về email của tài khoản", example = "0912345678")
    @NotBlank(message = "{validation.required}")
    @Size(max = 255, message = "{validation.size.max}")
    @ValidIdentifier
    private String identifier;
}
