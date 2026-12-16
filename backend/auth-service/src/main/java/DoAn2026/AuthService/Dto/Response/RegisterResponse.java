package DoAn2026.AuthService.Dto.Response;

import DoAn2026.Common.Enums.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Kết quả đăng ký: tài khoản chờ xác thực OTP")
public class RegisterResponse {

    @Schema(format = "uuid")
    private String accountId;
    private String email;
    private AccountStatus status;
    private OtpSentResponse otp;
}
