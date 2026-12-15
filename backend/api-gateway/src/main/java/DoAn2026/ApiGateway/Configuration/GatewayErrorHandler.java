package DoAn2026.ApiGateway.Configuration;

import DoAn2026.ApiGateway.Utils.GatewayResponseWriter;
import DoAn2026.Common.Exception.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;

/**
 * Trả lỗi đúng format ApiResponse cho các trường hợp không qua được filter:
 * không có route (404), service phía sau không kết nối được (503), lỗi khác (500).
 * Order -2 để chạy trước DefaultErrorWebExceptionHandler của Spring Boot.
 */
@Slf4j
@Component
@Order(-2)
@RequiredArgsConstructor
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    private final GatewayResponseWriter writer;

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(ex);
        }
        if (ex instanceof ResponseStatusException rse) {
            return writeForStatus(exchange, rse.getStatusCode(), ex);
        }
        if (ex instanceof ConnectException || ex.getCause() instanceof ConnectException) {
            log.warn("Downstream unavailable for {}: {}", exchange.getRequest().getPath(), ex.getMessage());
            return writer.write(exchange, HttpStatus.SERVICE_UNAVAILABLE,
                    CommonErrorCode.INTERNAL_ERROR.getCode(), "error.service_unavailable");
        }
        log.error("Unhandled gateway error for {}", exchange.getRequest().getPath(), ex);
        return writer.write(exchange, CommonErrorCode.INTERNAL_ERROR);
    }

    private Mono<Void> writeForStatus(ServerWebExchange exchange, HttpStatusCode status, Throwable ex) {
        return switch (status.value()) {
            case 400 -> writer.write(exchange, CommonErrorCode.MALFORMED_REQUEST);
            case 401 -> writer.write(exchange, CommonErrorCode.UNAUTHENTICATED);
            case 403 -> writer.write(exchange, CommonErrorCode.FORBIDDEN);
            case 404 -> writer.write(exchange, CommonErrorCode.RESOURCE_NOT_FOUND);
            case 429 -> writer.write(exchange, CommonErrorCode.TOO_MANY_REQUESTS);
            case 502, 503, 504 -> {
                log.warn("Downstream unavailable for {}: {}", exchange.getRequest().getPath(), ex.getMessage());
                yield writer.write(exchange, HttpStatus.valueOf(status.value()),
                        CommonErrorCode.INTERNAL_ERROR.getCode(), "error.service_unavailable");
            }
            default -> {
                if (status.is5xxServerError()) {
                    log.error("Gateway error for {}", exchange.getRequest().getPath(), ex);
                }
                yield writer.write(exchange, HttpStatus.valueOf(status.value()),
                        CommonErrorCode.INTERNAL_ERROR.getCode(), CommonErrorCode.INTERNAL_ERROR.getMessageKey());
            }
        };
    }
}
