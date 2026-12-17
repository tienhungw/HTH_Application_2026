package DoAn2026.SocialService.Service;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.Common.Security.StompAuthChannelInterceptor;
import DoAn2026.Common.Security.StompSessionRegistry;
import DoAn2026.Common.Security.StompAuthChannelInterceptor.StompPrincipal;
import io.jsonwebtoken.Jwts;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Xác thực khung CONNECT của STOMP (class dùng chung trong common-lib).
 */
class StompAuthChannelInterceptorTest {

    private static final String USER_ID = "aaaaaaaa-0000-0000-0000-000000000001";

    private static KeyPair keyPair;
    private static JwtAccessTokenVerifier verifier;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        verifier = new JwtAccessTokenVerifier(Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
    }

    @Test
    void validAccessToken_setsPrincipal() {
        StompHeaderAccessor result = connect(interceptor(null, null), "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS));

        assertThat(result.getUser()).isInstanceOf(StompPrincipal.class);
        assertThat(result.getUser().getName()).isEqualTo(USER_ID.toString());
        assertThat(((StompPrincipal) result.getUser()).getRole()).isEqualTo("USER");
    }

    @Test
    void missingToken_isRejected() {
        assertThatThrownBy(() -> connect(interceptor(null, null), null)).isInstanceOf(MessagingException.class);
    }

    @Test
    void refreshToken_isRejected() {
        assertThatThrownBy(() -> connect(interceptor(null, null), "Bearer " + token(ApiConstants.TOKEN_TYPE_REFRESH)))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void blacklistedToken_isRejected() {
        assertThatThrownBy(() -> connect(interceptor("1", null), "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS)))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void tokenIssuedBeforeRevocation_isRejected() {
        long revokedBefore = Instant.now().plusSeconds(60).getEpochSecond();
        assertThatThrownBy(() -> connect(interceptor(null, String.valueOf(revokedBefore)),
                "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS)))
                .isInstanceOf(MessagingException.class);
    }

    @Test
    void nonConnectFrames_areNotChecked() {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.SEND);
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());

        assertThat(interceptor(null, null).preSend(message, null)).isSameAs(message);
    }

    @Test
    void tokenOfReplacedSession_isRejectedWithSessionReplaced() {
        StompSessionRegistry registry = new StompSessionRegistry();
        assertThatThrownBy(() -> connect(interceptor(null, null, "sid-new", registry),
                "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS, "sid-old")))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("SESSION_REPLACED");
        assertThat(registry.sessionsToReplace(USER_ID, "sid-new")).isEmpty();
    }

    @Test
    void tokenOfCurrentSession_isRegisteredWithItsSid() {
        StompSessionRegistry registry = new StompSessionRegistry();
        StompHeaderAccessor result = connect(interceptor(null, null, "sid-new", registry),
                "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS, "sid-new"));

        assertThat(((StompPrincipal) result.getUser()).getSessionId()).isEqualTo("sid-new");
        assertThat(registry.sessionsToReplace(USER_ID, "sid-new")).isEmpty();
        assertThat(registry.sessionsToReplace(USER_ID, "sid-newer")).containsExactly("stomp-1");
    }

    @Test
    void legacyTokenWithoutSid_isAccepted() {
        StompHeaderAccessor result = connect(interceptor(null, null, "sid-new", null),
                "Bearer " + token(ApiConstants.TOKEN_TYPE_ACCESS));
        assertThat(result.getUser()).isNotNull();
    }

    private static StompAuthChannelInterceptor interceptor(String blacklisted, String revokedBefore) {
        return interceptor(blacklisted, revokedBefore, null, null);
    }

    @SuppressWarnings("unchecked")
    private static StompAuthChannelInterceptor interceptor(String blacklisted, String revokedBefore,
                                                           String activeSession, StompSessionRegistry registry) {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.multiGet(anyList())).thenReturn(Arrays.asList(blacklisted, revokedBefore, activeSession));
        return new StompAuthChannelInterceptor(verifier, new BlockingTokenRevocationChecker(redis), registry);
    }

    private static StompHeaderAccessor connect(StompAuthChannelInterceptor interceptor, String authorization) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        accessor.setSessionId("stomp-1");
        if (authorization != null) {
            accessor.setNativeHeader(ApiConstants.HEADER_AUTHORIZATION, authorization);
        }
        accessor.setLeaveMutable(true);
        Message<byte[]> message = MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
        Message<?> result = interceptor.preSend(message, null);
        return StompHeaderAccessor.wrap(result);
    }

    private static String token(String type) {
        return token(type, null);
    }

    private static String token(String type, String sid) {
        Instant now = Instant.now();
        return Jwts.builder()
                .claim(ApiConstants.CLAIM_SESSION_ID, sid)
                .issuer(ApiConstants.JWT_ISSUER)
                .subject(USER_ID.toString())
                .id(UUID.randomUUID().toString())
                .claim(ApiConstants.CLAIM_ROLE, "USER")
                .claim(ApiConstants.CLAIM_TOKEN_TYPE, type)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(900)))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
    }
}
