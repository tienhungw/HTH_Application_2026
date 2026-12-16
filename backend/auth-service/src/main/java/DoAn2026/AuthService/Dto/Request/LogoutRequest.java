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
@Schema(description = "Đăng xuất khỏi thiết bị hiện tại")
public class LogoutRequest {

    @Schema(description = "Refresh token của thiết bị hiện tại")
    @NotBlank(message = "{validation.required}")
    private String refreshToken;
}
