package DoAn2026.AuthService.Configuration;

import DoAn2026.Common.Constants.ApiConstants;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Các nhóm cấu hình của Auth trong application.yaml (app.jwt, app.otp, app.login, app.admin).
 * Đăng ký bean ở AuthConfig. Thiếu khóa bắt buộc thì ứng dụng dừng ngay lúc khởi động (fail fast).
 */
public final class AuthProperties {
    private AuthProperties() {}

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.jwt")
    public static class JwtProperties {

        // Base64 của khóa RSA PKCS#8 DER (biến môi trường JWT_PRIVATE_KEY)
        @NotBlank(message = "JWT_PRIVATE_KEY is required (run infra/keys/generate-jwt-keys.sh)")
        private String privateKey;

        // Base64 của khóa RSA X.509 DER (biến môi trường JWT_PUBLIC_KEY)
        @NotBlank(message = "JWT_PUBLIC_KEY is required (run infra/keys/generate-jwt-keys.sh)")
        private String publicKey;

        @NotBlank
        private String issuer = ApiConstants.JWT_ISSUER;

        @NotNull
        private Duration accessTokenTtl = Duration.ofMinutes(15);

        @NotNull
        private Duration refreshTokenTtl = Duration.ofDays(7);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.otp")
    public static class OtpProperties {

        // Bí mật HMAC để băm mã OTP; lộ Redis cũng không suy ra được mã
        @NotBlank(message = "OTP_HMAC_SECRET is required")
        private String hmacSecret;

        @NotNull
        private Duration ttl = Duration.ofMinutes(5);

        @NotNull
        private Duration resendCooldown = Duration.ofSeconds(60);

        @Min(1)
        private int maxAttempts = 5;

        // Thời hạn của reset token sau khi xác thực OTP quên mật khẩu
        @NotNull
        private Duration resetTokenTtl = Duration.ofMinutes(10);

        // Thời gian giữ email mới đang chờ xác nhận
        @NotNull
        private Duration pendingEmailTtl = Duration.ofMinutes(5);
    }

    // Chống dò mật khẩu: sai quá số lần cho phép thì tạm khóa đăng nhập
    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.login")
    public static class LoginProperties {

        @Min(1)
        private int maxFailedAttempts = 5;

        @NotNull
        private Duration lockDuration = Duration.ofMinutes(15);
    }

    // Phiên đăng nhập: role trong danh sách chỉ có một phiên, đăng nhập mới thì phiên cũ bị đăng xuất
    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.session")
    public static class SessionProperties {

        @NotNull
        private List<String> singleSessionRoles = new ArrayList<>(List.of(ApiConstants.ROLE_USER));

        public boolean isSingleSession(String role) {
            return role != null && singleSessionRoles.stream().anyMatch(role::equalsIgnoreCase);
        }
    }

    // Tài khoản admin tạo sẵn khi khởi động lần đầu (ADMIN_EMAIL, ADMIN_PHONE, ADMIN_PASSWORD)
    @Getter
    @Setter
    @NoArgsConstructor
    @ConfigurationProperties(prefix = "app.admin")
    public static class AdminProperties {

        private String email;
        private String phone;
        private String password;

        public boolean isConfigured() {
            return StringUtils.hasText(email) && StringUtils.hasText(phone) && StringUtils.hasText(password);
        }
    }

    /**
     * Đăng nhập bằng Google / Facebook. Khóa để trống thì nhà cung cấp đó tắt: API trả SOCIAL_PROVIDER_DISABLED,
     * mọi chức năng khác chạy như cũ. Không ghi khóa thật vào repo.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @Validated
    @ConfigurationProperties(prefix = "app.social")
    public static class SocialProperties {

        // Gọi Google/Facebook quá thời gian này thì trả SOCIAL_PROVIDER_UNAVAILABLE
        @NotNull
        private Duration timeout = Duration.ofSeconds(5);

        private Google google = new Google();
        private Facebook facebook = new Facebook();

        @Getter
        @Setter
        @NoArgsConstructor
        public static class Google {
            // OAuth client ID của app Android, iOS, Web (GOOGLE_CLIENT_IDS, phân tách bằng dấu phẩy): aud của ID token
            private List<String> clientIds = new ArrayList<>();
            // Bộ khóa công khai (JWK) của Google để kiểm tra chữ ký ID token
            @NotBlank
            private String jwksUri = "https://www.googleapis.com/oauth2/v3/certs";
            // Dùng khi response JWKS không có Cache-Control max-age
            @NotNull
            private Duration defaultKeyCacheTtl = Duration.ofHours(1);

            public List<String> configuredClientIds() {
                return clientIds.stream().filter(StringUtils::hasText).map(String::trim).toList();
            }

            public boolean isEnabled() {
                return !configuredClientIds().isEmpty();
            }
        }

        @Getter
        @Setter
        @NoArgsConstructor
        public static class Facebook {
            public static final String DEFAULT_GRAPH_VERSION = "v21.0";

            private String appId;
            private String appSecret;
            // Phiên bản Graph API, ví dụ v21.0 (FACEBOOK_GRAPH_VERSION); để trống thì dùng DEFAULT_GRAPH_VERSION
            private String graphVersion = DEFAULT_GRAPH_VERSION;
            @NotBlank
            private String graphUrl = "https://graph.facebook.com";

            public boolean isEnabled() {
                return StringUtils.hasText(appId) && StringUtils.hasText(appSecret);
            }

            public String effectiveGraphVersion() {
                return StringUtils.hasText(graphVersion) ? graphVersion.trim() : DEFAULT_GRAPH_VERSION;
            }
        }
    }
}
