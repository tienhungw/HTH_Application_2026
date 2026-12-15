package DoAn2026.ApiGateway.Filter;

import DoAn2026.ApiGateway.Configuration.GatewayAppProperties;
import DoAn2026.ApiGateway.Security.TokenRevocationChecker;
import DoAn2026.ApiGateway.Utils.GatewayResponseWriter;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Exception.CommonErrorCode;
import DoAn2026.Common.Exception.SessionErrorCode;
import DoAn2026.Common.Security.JwtAccessTokenVerifier.VerifiedToken;
import DoAn2026.Common.Security.JwtAccessTokenVerifier;
import DoAn2026.Common.Security.TokenStatus;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Cửa xác thực duy nhất của hệ thống. Thứ tự xử lý:
 * 1. Luôn xóa X-User-Id, X-User-Role, X-Internal-Token do client gửi (chống giả mạo).
 * 2. /internal/** -> 404, không bao giờ cho ra ngoài.
 * 3. Đường dẫn công khai (app.gateway.public-paths) -> cho qua không cần token.
 * 4. Còn lại: bắt buộc Bearer access token hợp lệ, chưa bị thu hồi; /api/v1/admin/** cần role ADMIN.
 *    Token của phiên đã bị thay (tài khoản đăng nhập ở nơi khác) -> 401 SESSION_REPLACED (2023).
 *    Hợp lệ thì gắn X-User-Id, X-User-Role rồi chuyển xuống service (giữ nguyên Authorization).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    public static final int ORDER = CorrelationIdGlobalFilter.ORDER + 1;

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    private final GatewayAppProperties properties;
    private final JwtAccessTokenVerifier jwtVerifier;
    private final TokenRevocationChecker revocationChecker;
    private final GatewayResponseWriter writer;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().pathWithinApplication().value();
        String method = request.getMethod().name();

        ServerHttpRequest sanitized = request.mutate()
                .headers(h -> {
                    h.remove(ApiConstants.HEADER_USER_ID);
                    h.remove(ApiConstants.HEADER_USER_ROLE);
                    h.remove(ApiConstants.HEADER_INTERNAL_TOKEN);
                })
                .build();
        ServerWebExchange sanitizedExchange = exchange.mutate().request(sanitized).build();

        if (path.startsWith(ApiConstants.INTERNAL_BASE + "/")) {
            return writer.write(sanitizedExchange, CommonErrorCode.RESOURCE_NOT_FOUND);
        }
        if (isPublic(method, path)) {
            return chain.filter(sanitizedExchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(ApiConstants.BEARER_PREFIX)) {
            return writer.write(sanitizedExchange, CommonErrorCode.UNAUTHENTICATED);
        }

        // Sai chữ ký/issuer, hết hạn, thiếu claim hoặc là refresh token: 401 như nhau
        VerifiedToken token;
        try {
            token = jwtVerifier.verify(authHeader.substring(ApiConstants.BEARER_PREFIX.length()).trim());
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("JWT rejected: {}", ex.getMessage());
            return writer.write(sanitizedExchange, CommonErrorCode.UNAUTHENTICATED);
        }

        return revocationChecker.check(token).flatMap(status -> {
            if (status == TokenStatus.SESSION_REPLACED) {
                return writer.write(sanitizedExchange, SessionErrorCode.SESSION_REPLACED);
            }
            if (status != TokenStatus.VALID) {
                return writer.write(sanitizedExchange, CommonErrorCode.UNAUTHENTICATED);
            }
            if (path.startsWith(ApiConstants.ADMIN_BASE + "/")
                    && !ApiConstants.ROLE_ADMIN.equals(token.getRole())) {
                return writer.write(sanitizedExchange, CommonErrorCode.FORBIDDEN);
            }
            ServerHttpRequest authenticated = sanitized.mutate()
                    .header(ApiConstants.HEADER_USER_ID, token.getUserId())
                    .header(ApiConstants.HEADER_USER_ROLE, token.getRole() == null ? "" : token.getRole())
                    .build();
            return chain.filter(exchange.mutate().request(authenticated).build());
        });
    }

    private boolean isPublic(String method, String path) {
        for (GatewayAppProperties.PublicPath publicPath : properties.getPublicPaths()) {
            boolean methodMatches = !StringUtils.hasText(publicPath.getMethod())
                    || publicPath.getMethod().equalsIgnoreCase(method);
            if (methodMatches && PATH_MATCHER.match(publicPath.getPath(), path)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
