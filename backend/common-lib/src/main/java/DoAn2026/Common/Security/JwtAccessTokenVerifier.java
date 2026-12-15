package DoAn2026.Common.Security;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Utils.Ids;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;

/**
 * Xác thực access token RS256 cho kết nối không đi qua kiểm tra JWT của Gateway (khung CONNECT của STOMP).
 * Quy tắc giống api-gateway JwtService. Không tự đăng ký bean: service nào cần thì tự khai báo.
 */
@Slf4j
public class JwtAccessTokenVerifier {

    private static final String ALGORITHM_RS256 = "RS256";

    private final PublicKey publicKey;

    public JwtAccessTokenVerifier(String base64PublicKey) {
        this.publicKey = loadPublicKey(base64PublicKey);
    }

    public boolean isConfigured() {
        return publicKey != null;
    }

    /**
     * @throws JwtException token sai chữ ký, sai issuer, hết hạn, thiếu claim hoặc không phải access token
     */
    public VerifiedToken verify(String token) {
        if (publicKey == null) {
            throw new JwtException("JWT public key is not configured");
        }
        Jws<Claims> jws = Jwts.parser()
                .verifyWith(publicKey)
                .requireIssuer(ApiConstants.JWT_ISSUER)
                .build()
                .parseSignedClaims(token);
        if (!ALGORITHM_RS256.equals(jws.getHeader().getAlgorithm())) {
            throw new JwtException("Unexpected JWT algorithm");
        }
        Claims claims = jws.getPayload();
        // Refresh token không được dùng để mở kết nối
        if (!ApiConstants.TOKEN_TYPE_ACCESS.equals(claims.get(ApiConstants.CLAIM_TOKEN_TYPE, String.class))) {
            throw new JwtException("Not an access token");
        }
        if (claims.getSubject() == null || claims.getId() == null || claims.getIssuedAt() == null
                || claims.getExpiration() == null) {
            throw new JwtException("Missing required JWT claims");
        }
        String userId;
        try {
            userId = Ids.normalize(claims.getSubject());
        } catch (IllegalArgumentException e) {
            throw new JwtException("JWT subject is not a valid id");
        }
        return VerifiedToken.builder()
                .userId(userId)
                .role(claims.get(ApiConstants.CLAIM_ROLE, String.class))
                .jti(claims.getId())
                .sessionId(claims.get(ApiConstants.CLAIM_SESSION_ID, String.class))
                .issuedAt(claims.getIssuedAt().toInstant())
                .expiresAt(claims.getExpiration().toInstant())
                .build();
    }

    private static PublicKey loadPublicKey(String base64) {
        if (base64 == null || base64.isBlank()) {
            log.error("JWT_PUBLIC_KEY is empty: every token will be rejected");
            return null;
        }
        try {
            byte[] der = Base64.getDecoder().decode(base64.replaceAll("\\s", ""));
            return KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(der));
        } catch (Exception e) {
            throw new IllegalStateException("JWT_PUBLIC_KEY is not a valid Base64 X.509 RSA public key", e);
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class VerifiedToken {
        private String userId;
        private String role;
        private String jti;
        // Claim sid; null với token cấp trước khi có phiên đăng nhập đơn
        private String sessionId;
        private Instant issuedAt;
        private Instant expiresAt;
    }
}
