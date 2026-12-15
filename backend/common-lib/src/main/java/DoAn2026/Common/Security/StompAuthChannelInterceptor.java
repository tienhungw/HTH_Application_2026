package DoAn2026.Common.Security;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.SessionErrorCode;
import DoAn2026.Common.Security.JwtAccessTokenVerifier.VerifiedToken;
import io.jsonwebtoken.JwtException;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

import java.security.Principal;

/**
 * Xác thực WebSocket STOMP ở khung CONNECT bằng header "Authorization: Bearer &lt;access token&gt;".
 * Bước bắt tay HTTP không cần token (trình duyệt và React Native không gắn header tùy ý được),
 * nên Gateway cho qua và việc xác thực diễn ra ở đây. Sai hoặc thiếu token thì ném MessagingException:
 * Spring trả khung ERROR và đóng kết nối.
 * Token thuộc phiên đăng nhập đã bị thay (đăng nhập nơi khác) bị từ chối với message chứa "SESSION_REPLACED".
 * Có StompSessionRegistry thì ghi lại sid của phiên để đóng khi tài khoản đăng nhập ở nơi khác.
 */
@Slf4j
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtAccessTokenVerifier verifier;
    private final BlockingTokenRevocationChecker revocationChecker;
    private final StompSessionRegistry sessionRegistry;

    public StompAuthChannelInterceptor(JwtAccessTokenVerifier verifier,
                                       BlockingTokenRevocationChecker revocationChecker) {
        this(verifier, revocationChecker, null);
    }

    public StompAuthChannelInterceptor(JwtAccessTokenVerifier verifier,
                                       BlockingTokenRevocationChecker revocationChecker,
                                       StompSessionRegistry sessionRegistry) {
        this.verifier = verifier;
        this.revocationChecker = revocationChecker;
        this.sessionRegistry = sessionRegistry;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() != StompCommand.CONNECT) {
            return message;
        }
        String header = accessor.getFirstNativeHeader(ApiConstants.HEADER_AUTHORIZATION);
        if (header == null || !header.startsWith(ApiConstants.BEARER_PREFIX)) {
            throw new MessagingException("Missing bearer token");
        }
        VerifiedToken token;
        try {
            token = verifier.verify(header.substring(ApiConstants.BEARER_PREFIX.length()).trim());
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("STOMP CONNECT rejected: {}", e.getMessage());
            throw new MessagingException("Invalid token");
        }
        TokenStatus status = revocationChecker.check(token);
        if (status == TokenStatus.SESSION_REPLACED) {
            throw new MessagingException(SessionErrorCode.SESSION_REPLACED.name());
        }
        if (status != TokenStatus.VALID) {
            throw new MessagingException("Token revoked");
        }
        accessor.setUser(new StompPrincipal(token.getUserId(), token.getRole(), token.getSessionId()));
        if (sessionRegistry != null) {
            sessionRegistry.register(accessor.getSessionId(), token.getUserId(), token.getSessionId());
        }
        return message;
    }

    /**
     * Người dùng của phiên STOMP. getName() là userId để convertAndSendToUser(userId, ...) tới đúng người.
     */
    @Getter
    public static class StompPrincipal implements Principal {
        private final String userId;
        private final String role;
        // sid của token dùng lúc CONNECT (null với token cũ)
        private final String sessionId;

        public StompPrincipal(String userId, String role) {
            this(userId, role, null);
        }

        public StompPrincipal(String userId, String role, String sessionId) {
            this.userId = userId;
            this.role = role;
            this.sessionId = sessionId;
        }

        @Override
        public String getName() {
            return userId;
        }
    }
}
