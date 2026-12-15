package DoAn2026.ApiGateway.Filter;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Utils.Ids;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;


/**
 * Sinh X-Correlation-Id nếu client chưa gửi, chuyển xuống service và trả lại trong response.
 */
@Component
public class CorrelationIdGlobalFilter implements GlobalFilter, Ordered {

    public static final int ORDER = Ordered.HIGHEST_PRECEDENCE;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String existing = request.getHeaders().getFirst(ApiConstants.HEADER_CORRELATION_ID);
        String cid = (existing == null || existing.isBlank()) ? Ids.newId() : existing;
        ServerHttpRequest mutated = request.mutate()
                .header(ApiConstants.HEADER_CORRELATION_ID, cid)
                .build();
        exchange.getResponse().getHeaders().set(ApiConstants.HEADER_CORRELATION_ID, cid);
        return chain.filter(exchange.mutate().request(mutated).build());
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
