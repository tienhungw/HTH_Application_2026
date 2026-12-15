package DoAn2026.ApiGateway.Utils;

import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Exception.ErrorCode;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Ghi body lỗi JSON đúng format ApiResponse, message dịch theo Accept-Language (vi mặc định, en).
 */
@Component
@RequiredArgsConstructor
public class GatewayResponseWriter {

    private static final List<Locale> SUPPORTED_LOCALES = List.of(Locale.forLanguageTag("vi"), Locale.ENGLISH);

    private final ObjectMapper objectMapper;
    private final MessageSource messageSource;

    public Mono<Void> write(ServerWebExchange exchange, ErrorCode code) {
        return write(exchange, code.getHttpStatus(), code.getCode(), code.getMessageKey());
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status, int code, String messageKey) {
        Locale locale = resolveLocale(exchange.getRequest().getHeaders().getFirst(HttpHeaders.ACCEPT_LANGUAGE));
        String message = messageSource.getMessage(messageKey, null, messageKey, locale);

        byte[] body;
        try {
            body = objectMapper.writeValueAsBytes(ApiResponse.error(code, message));
        } catch (JsonProcessingException e) {
            body = ("{\"code\":" + code + "}").getBytes(StandardCharsets.UTF_8);
        }

        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().setContentLength(body.length);
        DataBuffer buffer = response.bufferFactory().wrap(body);
        return response.writeWith(Mono.just(buffer));
    }

    private static Locale resolveLocale(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return SUPPORTED_LOCALES.get(0);
        }
        try {
            Locale match = Locale.lookup(Locale.LanguageRange.parse(acceptLanguage), SUPPORTED_LOCALES);
            return match != null ? match : SUPPORTED_LOCALES.get(0);
        } catch (IllegalArgumentException e) {
            return SUPPORTED_LOCALES.get(0);
        }
    }
}
