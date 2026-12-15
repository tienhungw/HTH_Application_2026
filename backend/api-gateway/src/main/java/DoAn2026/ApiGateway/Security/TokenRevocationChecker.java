package DoAn2026.ApiGateway.Security;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Security.JwtAccessTokenVerifier.VerifiedToken;
import DoAn2026.Common.Security.TokenStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

/**
 * Kiểm tra token còn dùng được không bằng một lệnh MGET (luật chung ở common-lib TokenStatus.evaluate):
 * - auth:bl:{jti} tồn tại -> token bị đăng xuất.
 * - auth:revoked-before:{userId} có giá trị và iat nhỏ hơn -> mọi phiên cũ đã bị thu hồi
 *   (đổi mật khẩu, khóa tài khoản...).
 * - auth:active-session:{userId} khác sid của token -> tài khoản đã đăng nhập ở nơi khác (SESSION_REPLACED).
 * Redis lỗi thì cho qua và log WARN, không để Redis làm sập cả hệ thống.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenRevocationChecker {

    private static final Duration REDIS_TIMEOUT = Duration.ofSeconds(2);

    private final ReactiveStringRedisTemplate redis;

    public Mono<Boolean> isRevoked(VerifiedToken token) {
        return check(token).map(status -> status != TokenStatus.VALID);
    }

    public Mono<TokenStatus> check(VerifiedToken token) {
        List<String> keys = List.of(
                RedisKeys.authBlacklist(token.getJti()),
                RedisKeys.authRevokedBefore(token.getUserId()),
                RedisKeys.authActiveSession(token.getUserId()));

        return redis.opsForValue().multiGet(keys)
                .timeout(REDIS_TIMEOUT)
                .map(values -> TokenStatus.evaluate(valueAt(values, 0), valueAt(values, 1), valueAt(values, 2),
                        token.getSessionId(), token.getIssuedAt().getEpochSecond()))
                .defaultIfEmpty(TokenStatus.VALID)
                .onErrorResume(ex -> {
                    log.warn("Redis unavailable, skipping token revocation check: {}", ex.getMessage());
                    return Mono.just(TokenStatus.VALID);
                });
    }

    private static String valueAt(List<String> values, int index) {
        return index < values.size() ? values.get(index) : null;
    }
}
