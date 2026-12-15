package DoAn2026.ApiGateway.Configuration;

import DoAn2026.Common.Configuration.VietnamTimeModule;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Constants.RedisKeys;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RedisRateLimiter;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Bean của Gateway: message i18n, CORS, rate limit.
 */
@Configuration
public class GatewayConfig {

    // Lỗi do gateway trả (401, 429...): LocalDateTime ghi kèm +07:00 như các service; Spring Boot tự cài bean Module
    @Bean
    public VietnamTimeModule vietnamTimeModule() {
        return new VietnamTimeModule();
    }

    // Request đi qua Nginx: chỉ tin giá trị cuối cùng trong X-Forwarded-For (do Nginx gắn)
    private static final XForwardedRemoteAddressResolver IP_RESOLVER = XForwardedRemoteAddressResolver.maxTrustedIndex(1);

    // Dùng chung bộ message i18n/common-messages của common-lib để trả lỗi đã dịch
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasenames("i18n/common-messages");
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        source.setUseCodeAsDefaultMessage(true);
        source.setFallbackToSystemLocale(false);
        source.setDefaultLocale(Locale.forLanguageTag("vi"));
        return source;
    }

    // App React Native trên điện thoại không cần CORS; cấu hình này phục vụ Expo web và công cụ chạy trên trình duyệt
    /**
     * Xác thực access token bằng lớp chung của common-lib (cùng luật với WebSocket của các service): chỉ kiểm tra
     * chữ ký và claim trên CPU, không chặn luồng, nên dùng được trong gateway reactive.
     */
    @Bean
    public JwtAccessTokenVerifier jwtAccessTokenVerifier(GatewayAppProperties properties) {
        return new JwtAccessTokenVerifier(properties.getJwtPublicKey());
    }

    @Bean
    public CorsWebFilter corsWebFilter(GatewayAppProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.getCorsAllowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE, HttpHeaders.ACCEPT_LANGUAGE));
        cors.setExposedHeaders(List.of(ApiConstants.HEADER_CORRELATION_ID));
        cors.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return new CorsWebFilter(source);
    }

    // Mặc định: 50 request/giây, burst 100, theo userId (nếu đã đăng nhập) hoặc IP
    @Bean
    @Primary
    public RedisRateLimiter defaultRateLimiter() {
        return new RedisRateLimiter(50, 100, 1);
    }

    // Đăng nhập, đăng ký, gửi lại OTP, quên mật khẩu: tối đa 5 request/phút/IP
    // (mỗi request tốn 12 token, burst 60 token, hồi 1 token/giây)
    @Bean
    public RedisRateLimiter authRateLimiter() {
        return new RedisRateLimiter(1, 60, 12);
    }

    // Chạy sau JwtAuthGlobalFilter nên X-User-Id ở đây là do Gateway gắn, không phải client gửi
    @Bean
    @Primary
    public KeyResolver userOrIpKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders().getFirst(ApiConstants.HEADER_USER_ID);
            if (userId != null && !userId.isBlank()) {
                return Mono.just(RedisKeys.gatewayRateLimit("user:" + userId));
            }
            return Mono.just(RedisKeys.gatewayRateLimit("ip:" + clientIp(exchange)));
        };
    }

    // Key riêng để không dùng chung bucket với defaultRateLimiter
    @Bean
    public KeyResolver authIpKeyResolver() {
        return exchange -> Mono.just(RedisKeys.gatewayRateLimit("auth-ip:" + clientIp(exchange)));
    }

    private static String clientIp(ServerWebExchange exchange) {
        InetSocketAddress address = IP_RESOLVER.resolve(exchange);
        if (address == null) {
            return "unknown";
        }
        return address.getAddress() != null ? address.getAddress().getHostAddress() : address.getHostString();
    }
}
