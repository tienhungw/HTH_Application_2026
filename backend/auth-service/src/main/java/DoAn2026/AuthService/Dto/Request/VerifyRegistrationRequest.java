package DoAn2026.AuthService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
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
@Schema(description = "Xác thực email đăng ký bằng OTP")
public class VerifyRegistrationRequest {

    @Schema(description = "Email đã dùng khi đăng ký", example = "nguyenvana@gmail.com")
    @NotBlank(message = "{validation.required}")
    @Email(message = "{validation.email.invalid}")
    @Size(max = 255, message = "{validation.size.max}")
    private String email;

    @Schema(description = "Mã OTP 6 chữ số gửi qua email", example = "123456")
    @NotBlank(message = "{validation.required}")
    @Pattern(regexp = "^[0-9]{6}$", message = "{validation.otp.invalid}")
    private String otp;
}
