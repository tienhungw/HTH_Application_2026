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
@Schema(description = "Cặp token đăng nhập")
public class AuthTokenResponse {

    public static final String TOKEN_TYPE_BEARER = "Bearer";

    @Schema(description = "Gửi trong header Authorization: Bearer <accessToken>")
    private String accessToken;

    @Schema(description = "Dùng để lấy access token mới khi hết hạn; mỗi lần làm mới sẽ nhận refresh token mới")
    private String refreshToken;

    @Builder.Default
    private String tokenType = TOKEN_TYPE_BEARER;

    @Schema(description = "Thời gian sống của access token (giây)")
    private long accessTokenExpiresIn;

    @Schema(description = "Thời gian sống của refresh token (giây)")
    private long refreshTokenExpiresIn;

    private AccountResponse account;

    @Schema(description = "Chỉ có ý nghĩa ở POST /auth/social: true khi tài khoản vừa được tạo (đăng ký lần đầu). "
            + "App nên đưa người dùng vào màn hình nhập hồ sơ / số điện thoại")
    private boolean newAccount;
}
