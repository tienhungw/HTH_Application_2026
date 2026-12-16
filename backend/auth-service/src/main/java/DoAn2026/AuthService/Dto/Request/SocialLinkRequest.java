package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Enums.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@Schema(description = "Liên kết thêm Google hoặc Facebook vào tài khoản đang đăng nhập")
public class SocialLinkRequest {

    @Schema(description = "Nhà cung cấp", example = "GOOGLE")
    @NotNull(message = "{validation.not_null}")
    private SocialProvider provider;

    @Schema(description = "GOOGLE: ID token (idToken từ Google Sign-In SDK). FACEBOOK: user access token từ Facebook Login SDK")
    @NotBlank(message = "{validation.required}")
    @Size(max = 4096, message = "{validation.size.max}")
    private String token;
}
