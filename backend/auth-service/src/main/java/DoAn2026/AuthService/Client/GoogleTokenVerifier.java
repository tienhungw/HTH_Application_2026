package DoAn2026.AuthService.Client;

import DoAn2026.AuthService.Configuration.AuthConfig;
import DoAn2026.AuthService.Configuration.AuthProperties.SocialProperties;
import DoAn2026.AuthService.Enums.SocialProvider;
import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.Common.Exception.AppException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import io.jsonwebtoken.security.Jwk;
import io.jsonwebtoken.security.JwkSet;
import io.jsonwebtoken.security.Jwks;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.security.Key;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Kiểm tra Google ID token theo tài liệu "Verify the Google ID token on your server side":
 * chữ ký RS256 bằng khóa công khai của Google (JWKS, cache theo Cache-Control), iss là accounts.google.com hoặc
 * https://accounts.google.com, aud thuộc GOOGLE_CLIENT_IDS, exp chưa qua.
 * Dùng jjwt sẵn có của dự án (Jwks.setParser đọc JWKS), không thêm thư viện Google.
 */
@Slf4j
@Component
public class GoogleTokenVerifier implements SocialTokenVerifier {

    static final Set<String> ISSUERS = Set.of("accounts.google.com", "https://accounts.google.com");
    private static final String ALGORITHM_RS256 = "RS256";
    private static final Pattern MAX_AGE = Pattern.compile("max-age=(\\d+)");
    // Lệch đồng hồ cho phép giữa server và Google
    private static final long CLOCK_SKEW_SECONDS = 60;
    // Gặp kid lạ thì tải lại khóa, nhưng không quá một lần mỗi khoảng này (chống bị ép gọi Google liên tục)
    private static final Duration MIN_REFRESH_INTERVAL = Duration.ofMinutes(1);

    private final SocialProperties.Google properties;
    private final RestClient restClient;
    private final Clock clock;

    private volatile KeyCache cache = new KeyCache(Map.of(), Instant.EPOCH, Instant.EPOCH);

    public GoogleTokenVerifier(SocialProperties properties,
                               @Qualifier(AuthConfig.SOCIAL_REST_CLIENT) RestClient restClient,
                               Clock clock) {
        this.properties = properties.getGoogle();
        this.restClient = restClient;
        this.clock = clock;
    }

    @Override
    public SocialProvider provider() {
        return SocialProvider.GOOGLE;
    }

    @Override
    public boolean isEnabled() {
        return properties.isEnabled();
    }

    @Override
    public SocialProfile verify(String idToken) {
        if (!isEnabled()) {
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_DISABLED);
        }
        Jws<Claims> jws;
        try {
            jws = Jwts.parser()
                    .keyLocator(new LocatorAdapter<>() {
                        @Override
                        protected Key locate(JwsHeader header) {
                            return publicKey(header.getKeyId());
                        }
                    })
                    .clock(() -> Date.from(clock.instant()))
                    .clockSkewSeconds(CLOCK_SKEW_SECONDS)
                    .build()
                    .parseSignedClaims(idToken);
        } catch (AppException e) {
            throw e;
        } catch (JwtException | IllegalArgumentException e) {
            // Không log token
            log.debug("Google ID token rejected: {}", e.getClass().getSimpleName());
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }
        if (!ALGORITHM_RS256.equals(jws.getHeader().getAlgorithm())) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }

        Claims claims = jws.getPayload();
        Set<String> audience = claims.getAudience() == null ? Set.of() : claims.getAudience();
        List<String> clientIds = properties.configuredClientIds();
        boolean audienceMatches = audience.stream().anyMatch(clientIds::contains);
        if (!ISSUERS.contains(claims.getIssuer()) || !audienceMatches || claims.getSubject() == null
                || claims.getExpiration() == null) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }

        String email = claims.get("email", String.class);
        boolean emailVerified = isTrue(claims.get("email_verified"));
        String hostedDomain = claims.get("hd", String.class);
        // Google có thẩm quyền với email khi đã xác minh và là @gmail.com hoặc tài khoản Workspace (có hd)
        boolean authoritative = email != null && emailVerified
                && (email.toLowerCase().endsWith("@gmail.com") || hostedDomain != null);
        return SocialProfile.builder()
                .provider(SocialProvider.GOOGLE)
                .providerUserId(claims.getSubject())
                .email(email)
                .emailVerified(emailVerified)
                .emailAuthoritative(authoritative)
                .name(claims.get("name", String.class))
                .pictureUrl(claims.get("picture", String.class))
                .build();
    }

    private PublicKey publicKey(String kid) {
        if (kid == null) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }
        Instant now = clock.instant();
        KeyCache current = cache;
        PublicKey key = current.keys().get(kid);
        boolean expired = !now.isBefore(current.expiresAt());
        boolean mayRefresh = expired || !now.isBefore(current.fetchedAt().plus(MIN_REFRESH_INTERVAL));
        if ((key == null || expired) && mayRefresh) {
            current = refresh(now);
            key = current.keys().get(kid);
        }
        if (key == null) {
            throw new AppException(AuthErrorCode.SOCIAL_TOKEN_INVALID);
        }
        return key;
    }

    private synchronized KeyCache refresh(Instant now) {
        KeyCache current = cache;
        // Luồng khác vừa tải xong thì dùng luôn
        if (current.fetchedAt().isAfter(now.minus(Duration.ofSeconds(1)))) {
            return current;
        }
        ResponseEntity<String> response;
        try {
            response = restClient.get().uri(properties.getJwksUri()).retrieve().toEntity(String.class);
        } catch (RestClientException e) {
            log.warn("Cannot fetch Google JWKS: {}", e.getClass().getSimpleName());
            if (!current.keys().isEmpty()) {
                // Google tạm lỗi: dùng tiếp khóa cũ (khóa xoay vòng chậm, thường vẫn còn hiệu lực)
                return current;
            }
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE);
        }
        Map<String, PublicKey> keys = new HashMap<>();
        try {
            JwkSet set = Jwks.setParser().build().parse(response.getBody());
            for (Jwk<?> jwk : set.getKeys()) {
                if (jwk.getId() != null && jwk.toKey() instanceof PublicKey publicKey) {
                    keys.put(jwk.getId(), publicKey);
                }
            }
        } catch (RuntimeException e) {
            log.warn("Cannot parse Google JWKS: {}", e.getClass().getSimpleName());
            throw new AppException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE);
        }
        KeyCache fresh = new KeyCache(Collections.unmodifiableMap(keys), now, now.plus(maxAge(response)));
        cache = fresh;
        return fresh;
    }

    private Duration maxAge(ResponseEntity<String> response) {
        String cacheControl = response.getHeaders().getCacheControl();
        if (cacheControl != null) {
            Matcher matcher = MAX_AGE.matcher(cacheControl);
            if (matcher.find()) {
                return Duration.ofSeconds(Long.parseLong(matcher.group(1)));
            }
        }
        return properties.getDefaultKeyCacheTtl();
    }

    // email_verified có thể là boolean hoặc chuỗi "true"
    private static boolean isTrue(Object value) {
        return Boolean.TRUE.equals(value) || "true".equalsIgnoreCase(String.valueOf(value));
    }

    private static final class KeyCache {
        private final Map<String, PublicKey> keys;
        private final Instant fetchedAt;
        private final Instant expiresAt;

        private KeyCache(Map<String, PublicKey> keys, Instant fetchedAt, Instant expiresAt) {
            this.keys = keys;
            this.fetchedAt = fetchedAt;
            this.expiresAt = expiresAt;
        }

        Map<String, PublicKey> keys() {
            return keys;
        }

        Instant fetchedAt() {
            return fetchedAt;
        }

        Instant expiresAt() {
            return expiresAt;
        }
    }
}
