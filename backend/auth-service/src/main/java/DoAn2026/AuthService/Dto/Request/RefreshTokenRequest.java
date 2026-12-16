package DoAn2026.AuthService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
@Schema(description = "Làm mới access token bằng refresh token")
public class RefreshTokenRequest {

    @Schema(description = "Refresh token nhận được khi đăng nhập")
    @NotBlank(message = "{validation.required}")
    private String refreshToken;
}
