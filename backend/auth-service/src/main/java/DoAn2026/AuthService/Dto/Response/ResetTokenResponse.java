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
@Schema(description = "Token dùng một lần để đặt lại mật khẩu")
public class ResetTokenResponse {

    private String resetToken;

    @Schema(description = "Thời hạn của reset token (giây)", example = "600")
    private long expiresInSeconds;
}
