package DoAn2026.ApiGateway.Filter;

import DoAn2026.ApiGateway.Configuration.GatewayAppProperties;
import DoAn2026.ApiGateway.Security.TokenRevocationChecker;
import DoAn2026.ApiGateway.Utils.GatewayResponseWriter;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.Common.Security.TokenStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.jsonwebtoken.Jwts;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Gateway trả 401 với mã SESSION_REPLACED (2023) và câu thông báo đã dịch cho token của phiên đã bị thay.
 */
class JwtAuthGlobalFilterTest {

    private static KeyPair keyPair;

    @BeforeAll
    static void keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @Test
    void replacedSession_returns401WithSessionReplacedCode() {
        TokenRevocationChecker checker = mock(TokenRevocationChecker.class);
        when(checker.check(any())).thenReturn(Mono.just(TokenStatus.SESSION_REPLACED));
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        MockServerWebExchange exchange = exchange("vi");

        filter(checker).filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        String body = exchange.getResponse().getBodyAsString().block();
        assertThat(body).contains("\"code\":2023")
                .contains("Tài khoản của bạn vừa được đăng nhập trên một thiết bị khác.");
        verify(chain, never()).filter(any());
    }

    @Test
    void refreshToken_isRejectedWith401_withoutCheckingRedis() {
        TokenRevocationChecker checker = mock(TokenRevocationChecker.class);
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        MockServerWebExchange exchange = exchange("en", "refresh");

        filter(checker).filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("\"code\":1002");
        verify(checker, never()).check(any());
        verify(chain, never()).filter(any());
    }

    @Test
    void currentSession_passesThrough() {
        TokenRevocationChecker checker = mock(TokenRevocationChecker.class);
        when(checker.check(any())).thenReturn(Mono.just(TokenStatus.VALID));
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenReturn(Mono.empty());

        filter(checker).filter(exchange("en"), chain).block();

        verify(chain).filter(any());
    }

    private static JwtAuthGlobalFilter filter(TokenRevocationChecker checker) {
        GatewayAppProperties properties = new GatewayAppProperties();
        properties.setJwtPublicKey(Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded()));
        ResourceBundleMessageSource messages = new ResourceBundleMessageSource();
        messages.setBasenames("i18n/common-messages");
        messages.setDefaultEncoding(StandardCharsets.UTF_8.name());
        messages.setFallbackToSystemLocale(false);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        return new JwtAuthGlobalFilter(properties, new JwtAccessTokenVerifier(properties.getJwtPublicKey()), checker,
                new GatewayResponseWriter(mapper, messages));
    }

    private static MockServerWebExchange exchange(String language) {
        return exchange(language, ApiConstants.TOKEN_TYPE_ACCESS);
    }

    private static MockServerWebExchange exchange(String language, String tokenType) {
        Instant now = Instant.now();
        String token = Jwts.builder()
                .issuer(ApiConstants.JWT_ISSUER)
                .subject(UUID.randomUUID().toString())
                .id(UUID.randomUUID().toString())
                .claim(ApiConstants.CLAIM_ROLE, "USER")
                .claim(ApiConstants.CLAIM_TOKEN_TYPE, tokenType)
                .claim(ApiConstants.CLAIM_SESSION_ID, "sid-old")
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(900)))
                .signWith(keyPair.getPrivate(), Jwts.SIG.RS256)
                .compact();
        return MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/runs/current")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .header(HttpHeaders.ACCEPT_LANGUAGE, language));
    }
}
