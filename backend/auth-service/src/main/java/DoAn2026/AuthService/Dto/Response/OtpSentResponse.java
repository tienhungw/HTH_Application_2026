package DoAn2026.AuthService.Dto.Response;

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
@Schema(description = "Kết quả gửi OTP")
public class OtpSentResponse {

    @Schema(description = "Email nhận mã đã được che bớt", example = "ng***@gmail.com")
    private String maskedEmail;

    @Schema(description = "Thời hạn của mã (giây)", example = "300")
    private long otpExpiresInSeconds;

    @Schema(description = "Số giây phải chờ trước khi được gửi lại", example = "60")
    private long resendAvailableInSeconds;
}
