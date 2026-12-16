package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Validator.ValidIdentifier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
@Schema(description = "Xác thực OTP quên mật khẩu để nhận reset token")
public class VerifyResetOtpRequest {

    @Schema(description = "Email hoặc số điện thoại đã dùng khi yêu cầu", example = "0912345678")
    @NotBlank(message = "{validation.required}")
    @Size(max = 255, message = "{validation.size.max}")
    @ValidIdentifier
    private String identifier;

    @Schema(description = "Mã OTP 6 chữ số", example = "123456")
    @NotBlank(message = "{validation.required}")
    @Pattern(regexp = "^[0-9]{6}$", message = "{validation.otp.invalid}")
    private String otp;
}
