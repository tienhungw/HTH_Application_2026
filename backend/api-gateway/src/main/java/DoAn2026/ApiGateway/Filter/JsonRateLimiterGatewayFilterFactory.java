package DoAn2026.ApiGateway.Filter;

import DoAn2026.ApiGateway.Utils.GatewayResponseWriter;
import DoAn2026.Common.Exception.CommonErrorCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.cloud.gateway.filter.ratelimit.RateLimiter;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.stereotype.Component;

/**
 * Giống RequestRateLimiter có sẵn của Spring Cloud Gateway, nhưng khi bị chặn thì trả
 * JSON ApiResponse (code 1006, HTTP 429) thay vì body rỗng.
 * Dùng trong application.yaml: name JsonRateLimiter, args rate-limiter và key-resolver là tên bean.
 */
@Component
public class JsonRateLimiterGatewayFilterFactory
        extends AbstractGatewayFilterFactory<JsonRateLimiterGatewayFilterFactory.Config> {

    private final BeanFactory beanFactory;
    private final GatewayResponseWriter writer;

    public JsonRateLimiterGatewayFilterFactory(BeanFactory beanFactory, GatewayResponseWriter writer) {
        super(Config.class);
        this.beanFactory = beanFactory;
        this.writer = writer;
    }

    @Override
    @SuppressWarnings("unchecked")
    public GatewayFilter apply(Config config) {
        RateLimiter<Object> limiter = beanFactory.getBean(config.getRateLimiter(), RateLimiter.class);
        KeyResolver keyResolver = beanFactory.getBean(config.getKeyResolver(), KeyResolver.class);

        return (exchange, chain) -> {
            Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
            String routeId = route != null ? route.getId() : "default";
            return keyResolver.resolve(exchange)
                    .defaultIfEmpty("anonymous")
                    .flatMap(key -> limiter.isAllowed(routeId, key))
                    .flatMap(response -> {
                        response.getHeaders().forEach((name, value) ->
                                exchange.getResponse().getHeaders().add(name, value));
                        if (response.isAllowed()) {
                            return chain.filter(exchange);
                        }
                        return writer.write(exchange, CommonErrorCode.TOO_MANY_REQUESTS);
                    });
        };
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Config {
        private String rateLimiter = "defaultRateLimiter";
        private String keyResolver = "userOrIpKeyResolver";
    }
}
