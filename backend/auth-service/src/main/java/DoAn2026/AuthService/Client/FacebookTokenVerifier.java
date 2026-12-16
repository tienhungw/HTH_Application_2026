package DoAn2026.AuthService.Client;

import DoAn2026.AuthService.Configuration.AuthConfig;
import DoAn2026.AuthService.Configuration.AuthProperties.SocialProperties;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.Common.Exception.AppException;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;
import java.util.function.Supplier;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Kiểm tra Facebook user access token theo tài liệu Facebook Login:
 * 1. GET /debug_token với app access token ({app-id}|{app-secret}): token còn hiệu lực (is_valid) và cấp cho đúng
 *    FACEBOOK_APP_ID (app_id). Thiếu bước này thì token của app khác cũng dùng được để đăng nhập.
 * 2. GET /me?fields=id,name,email,picture kèm appsecret_proof (HMAC-SHA256 của token, khóa là app secret).
 * Facebook không bảo đảm email đã được xác minh nên email Facebook không bao giờ dùng để tự liên kết tài khoản.
 * Không log token hay URL (URL chứa token); chỉ log tên lỗi.
 */
@Slf4j
@Component
public class FacebookTokenVerifier implements SocialTokenVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private final SocialProperties.Facebook properties;
    private final RestClient restClient;

    public FacebookTokenVerifier(SocialProperties properties,
                                 @Qualifier(AuthConfig.SOCIAL_REST_CLIENT) RestClient restClient) {
        this.properties = properties.getFacebook();
        this.restClient = restClient;
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.FACEBOOK;
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public SocialProfile verify(String accessToken) {
        if (!isEnabled()) {
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_DISABLED);
        }
        String appId = properties.getAppId().trim();
        String appSecret = properties.getAppSecret().trim();
        String base = properties.getGraphUrl() + "/" + properties.effectiveGraphVersion();

        JsonNode debug = call("debug_token", () -> restClient.get()
                .uri(base + "/debug_token?input_token={input}&access_token={app}", accessToken, appId + "|" + appSecret)
                .retrieve()
                .body(JsonNode.class));
        JsonNode data = debug == null ? null : debug.path("data");
        if (data == null || !data.path("is_valid").asBoolean(false)
                || !appId.equals(data.path("app_id").asText(null))) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }
        String userId = data.path("user_id").asText(null);

        JsonNode me = call("me", () -> restClient.get()
                .uri(base + "/me?fields={fields}&access_token={token}&appsecret_proof={proof}",
                        "id,name,email,picture", accessToken, appSecretProof(accessToken, appSecret))
                .retrieve()
                .body(JsonNode.class));
        String id = me == null ? null : me.path("id").asText(null);
        if (id == null || !id.equals(userId)) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }
        return SocialProfile.builder()
                .provider(SocialProvider.FACEBOOK)
                .providerUserId(id)
                .email(textOrNull(me.path("email")))
                .emailVerified(false)
                .emailAuthoritative(false)
                .name(textOrNull(me.path("name")))
                .pictureUrl(textOrNull(me.path("picture").path("data").path("url")))
                .build();
    }

    /**
     * 4xx từ Graph API: token sai/hết hạn/bị thu hồi (người dùng phải đăng nhập Facebook lại) -> SOCIAL_TOKEN_INVALID.
     * Lỗi mạng, timeout, 5xx -> SOCIAL_PROVIDER_UNAVAILABLE.
     */
    private JsonNode call(String endpoint, Supplier<JsonNode> request) {
        try {
            return request.get();
        } catch (HttpClientErrorException e) {
            log.warn("Facebook {} rejected the request: HTTP {}", endpoint, e.getStatusCode().value());
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        } catch (RestClientException e) {
            log.warn("Facebook {} unavailable: {}", endpoint, e.getClass().getSimpleName());
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE);
        }
    }

    static String appSecretProof(String accessToken, String appSecret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(appSecret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            return HexFormat.of().formatHex(mac.doFinal(accessToken.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }

    private static String textOrNull(JsonNode node) {
        return node == null || node.isMissingNode() || node.isNull() || node.asText().isBlank() ? null : node.asText();
    }
}
