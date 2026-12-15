package DoAn2026.Common.Security;

import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Security.JwtAccessTokenVerifier.VerifiedToken;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;

/**
 * Bản chặn (blocking) của api-gateway TokenRevocationChecker, quy tắc giống hệt ({@link TokenStatus#evaluate}),
 * một lệnh MGET: blacklist, revoked-before, active-session. Redis lỗi thì cho qua và log WARN,
 * không để Redis làm sập chức năng.
 */
@Slf4j
public class BlockingTokenRevocationChecker {

    private final StringRedisTemplate redis;

    public BlockingTokenRevocationChecker(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public boolean isRevoked(VerifiedToken token) {
        return check(token) != TokenStatus.VALID;
    }

    public TokenStatus check(VerifiedToken token) {
        try {
            List<String> values = redis.opsForValue().multiGet(List.of(
                    RedisKeys.authBlacklist(token.getJti()),
                    RedisKeys.authRevokedBefore(token.getUserId()),
                    RedisKeys.authActiveSession(token.getUserId())));
            if (values == null) {
                return TokenStatus.VALID;
            }
            return TokenStatus.evaluate(valueAt(values, 0), valueAt(values, 1), valueAt(values, 2),
                    token.getSessionId(), token.getIssuedAt().getEpochSecond());
        } catch (Exception e) {
            log.warn("Redis unavailable, skipping token revocation check: {}", e.getMessage());
            return TokenStatus.VALID;
        }
    }

    private static String valueAt(List<String> values, int index) {
        return index < values.size() ? values.get(index) : null;
    }

    /**
     * sid hiện hành của tài khoản (null nếu không có hoặc Redis lỗi). Dùng khi nhận auth.session-replaced để
     * đóng đúng các WebSocket cũ, kể cả khi event đến không theo thứ tự.
     */
    public String activeSession(String userId) {
        try {
            return redis.opsForValue().get(RedisKeys.authActiveSession(userId));
        } catch (Exception e) {
            log.warn("Redis unavailable, cannot read active session: {}", e.getMessage());
            return null;
        }
    }
}
