package DoAn2026.AuthService.Service;

import DoAn2026.AuthService.Configuration.AuthProperties.JwtProperties;
import DoAn2026.AuthService.Dto.Response.AuthTokenResponse;
import DoAn2026.AuthService.Entity.Account;
import DoAn2026.AuthService.Mapper.AccountMapper;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Utils.Ids;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;
import java.util.Set;

/**
 * Cấp, kiểm tra và thu hồi JWT (RS256). Trạng thái thu hồi lưu ở Redis để Gateway đọc được:
 * - consumeRefreshToken: GETDEL nguyên tử (rotation), trả null nếu token đã dùng hoặc đã thu hồi.
 * - revokeRefreshToken: xóa một refresh token nếu đúng chủ (đăng xuất một thiết bị).
 * - revokeAll: xóa mọi refresh token và đặt mốc revoked-before cho access token (đăng xuất mọi thiết bị).
 * - blacklistAccessToken: chặn một access token theo jti tới khi hết hạn.
 * - Phiên đăng nhập: mọi token mang claim sid; auth:active-session:{accountId} giữ sid hiện hành của tài khoản
 *   một phiên (SessionService quyết định khi nào đổi). Gateway từ chối token có sid khác (SESSION_REPLACED).
 */
@Slf4j
@Service
public class TokenService {

    private static final String KEY_ALGORITHM = "RSA";
    private static final String BLACKLIST_VALUE = "1";

    private final JwtProperties properties;
    private final StringRedisTemplate redis;
    private final PrivateKey privateKey;
    private final PublicKey publicKey;

    public TokenService(JwtProperties properties, StringRedisTemplate redis) {
        this.properties = properties;
        this.redis = redis;
        // Đọc khóa ngay khi khởi động: khóa sai định dạng thì service dừng luôn với thông báo rõ ràng
        this.privateKey = loadPrivateKey(properties.getPrivateKey());
        this.publicKey = loadPublicKey(properties.getPublicKey());
    }

    /**
     * Cấp cặp token cho phiên sessionId (claim sid). Không tự tạo phiên: dùng SessionService.
     */
    public AuthTokenResponse issueTokens(Account account, String sessionId) {
        Instant now = Instant.now();
        Duration accessTtl = properties.getAccessTokenTtl();
        Duration refreshTtl = properties.getRefreshTokenTtl();

        String accessToken = buildToken(account, ApiConstants.TOKEN_TYPE_ACCESS, Ids.newId(),
                sessionId, now, accessTtl);
        String refreshJti = Ids.newId();
        String refreshToken = buildToken(account, ApiConstants.TOKEN_TYPE_REFRESH, refreshJti, sessionId, now, refreshTtl);

        // Lưu refresh token để có thể thu hồi từng thiết bị (theo jti) hoặc toàn bộ (theo set của người dùng)
        String accountId = account.getId().toString();
        redis.opsForValue().set(RedisKeys.authRefreshToken(refreshJti), accountId, refreshTtl);
        String userSetKey = RedisKeys.authUserRefreshTokens(account.getId());
        redis.opsForSet().add(userSetKey, refreshJti);
        redis.expire(userSetKey, refreshTtl);

        return AuthTokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType(AuthTokenResponse.TOKEN_TYPE_BEARER)
                .accessTokenExpiresIn(accessTtl.toSeconds())
                .refreshTokenExpiresIn(refreshTtl.toSeconds())
                .account(AccountMapper.toResponse(account))
                .build();
    }

    public Optional<TokenClaims> parse(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(publicKey)
                    .requireIssuer(properties.getIssuer())
                    .build()
                    .parseSignedClaims(token.trim())
                    .getPayload();
            return Optional.of(TokenClaims.builder()
                    .subject(Ids.normalize(claims.getSubject()))
                    .jti(claims.getId())
                    .tokenType(claims.get(ApiConstants.CLAIM_TOKEN_TYPE, String.class))
                    .role(claims.get(ApiConstants.CLAIM_ROLE, String.class))
                    .sessionId(claims.get(ApiConstants.CLAIM_SESSION_ID, String.class))
                    .issuedAt(claims.getIssuedAt().toInstant())
                    .expiresAt(claims.getExpiration().toInstant())
                    .build());
        } catch (JwtException | IllegalArgumentException | NullPointerException ex) {
            log.debug("Token rejected: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    public String consumeRefreshToken(TokenClaims refreshClaims) {
        // GETDEL nguyên tử: hai request làm mới đồng thời bằng cùng một token thì chỉ một request thành công
        String owner = redis.opsForValue().getAndDelete(RedisKeys.authRefreshToken(refreshClaims.getJti()));
        redis.opsForSet().remove(RedisKeys.authUserRefreshTokens(refreshClaims.getSubject()), refreshClaims.getJti());
        return owner;
    }

    public void revokeRefreshToken(String jti, String accountId) {
        String key = RedisKeys.authRefreshToken(jti);
        String owner = redis.opsForValue().get(key);
        if (accountId.toString().equals(owner)) {
            redis.delete(key);
            redis.opsForSet().remove(RedisKeys.authUserRefreshTokens(accountId), jti);
        }
    }

    // Xóa mọi refresh token của tài khoản (không đụng access token): dùng khi mở phiên mới cho tài khoản một phiên
    public void revokeRefreshTokens(String accountId) {
        String userSetKey = RedisKeys.authUserRefreshTokens(accountId);
        Set<String> jtis = redis.opsForSet().members(userSetKey);
        if (jtis != null && !jtis.isEmpty()) {
            redis.delete(jtis.stream().map(RedisKeys::authRefreshToken).toList());
        }
        redis.delete(userSetKey);
    }

    public void revokeAll(String accountId) {
        revokeRefreshTokens(accountId);

        // Không cộng thêm 1 giây: token mới cấp ngay sau đây (đổi mật khẩu) có iat bằng mốc này
        // và Gateway chỉ từ chối token có iat nhỏ hơn hẳn mốc
        long revokedBefore = Instant.now().getEpochSecond();
        redis.opsForValue().set(RedisKeys.authRevokedBefore(accountId), String.valueOf(revokedBefore),
                properties.getAccessTokenTtl());
    }

    /**
     * Đặt sid hiện hành (TTL = hạn refresh token) và trả sid trước đó (null nếu chưa có).
     */
    public String swapActiveSession(String accountId, String sessionId) {
        String key = RedisKeys.authActiveSession(accountId);
        String previous = redis.opsForValue().getAndSet(key, sessionId);
        redis.expire(key, properties.getRefreshTokenTtl());
        return previous;
    }

    public String activeSession(String accountId) {
        return redis.opsForValue().get(RedisKeys.authActiveSession(accountId));
    }

    /**
     * Làm mới token của phiên sessionId: gia hạn khóa phiên. Khóa mất (hết hạn, Redis bị xóa) thì ghi lại,
     * không có phiên nào khác để so nên phiên đang làm mới được coi là hiện hành.
     */
    public void keepActiveSession(String accountId, String sessionId) {
        String key = RedisKeys.authActiveSession(accountId);
        Boolean created = redis.opsForValue().setIfAbsent(key, sessionId, properties.getRefreshTokenTtl());
        if (!Boolean.TRUE.equals(created)) {
            redis.expire(key, properties.getRefreshTokenTtl());
        }
    }

    public void blacklistAccessToken(TokenClaims accessClaims) {
        Duration remaining = Duration.between(Instant.now(), accessClaims.getExpiresAt());
        if (remaining.isNegative() || remaining.isZero()) {
            return;
        }
        redis.opsForValue().set(RedisKeys.authBlacklist(accessClaims.getJti()), BLACKLIST_VALUE, remaining);
    }

    private String buildToken(Account account, String type, String jti, String sessionId, Instant now, Duration ttl) {
        return Jwts.builder()
                .issuer(properties.getIssuer())
                .subject(account.getId().toString())
                .id(jti)
                .claim(ApiConstants.CLAIM_ROLE, account.getRole().name())
                .claim(ApiConstants.CLAIM_TOKEN_TYPE, type)
                .claim(ApiConstants.CLAIM_SESSION_ID, sessionId)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(ttl)))
                .signWith(privateKey, Jwts.SIG.RS256)
                .compact();
    }

    private static PrivateKey loadPrivateKey(String base64) {
        try {
            byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            return KeyFactory.getInstance(KEY_ALGORITHM).generatePrivate(new PKCS8EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT_PRIVATE_KEY is not a valid Base64 PKCS#8 RSA private key", e);
        }
    }

    private static PublicKey loadPublicKey(String base64) {
        try {
            byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            return KeyFactory.getInstance(KEY_ALGORITHM).generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT_PUBLIC_KEY is not a valid Base64 X.509 RSA public key", e);
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TokenClaims {
        private String subject;
        private String jti;
        private String tokenType;
        private String role;
        // Claim sid; null với token cấp trước khi có phiên đăng nhập đơn
        private String sessionId;
        private Instant issuedAt;
        private Instant expiresAt;
    }
}
