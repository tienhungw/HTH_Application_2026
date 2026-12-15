package DoAn2026.Common.Exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Lỗi phiên đăng nhập dùng ở nhiều service (api-gateway, auth-service, WebSocket của running/social),
 * nên đặt ở common-lib dù thuộc dải Auth (2xxx). AuthErrorCode không được dùng lại mã 2023.
 * Message: i18n/common-messages_*.properties.
 */
@Getter
public enum SessionErrorCode implements ErrorCode {

    // App nhận mã này thì báo "đăng nhập ở thiết bị khác" và đưa về màn hình đăng nhập (không tự refresh)
    SESSION_REPLACED(2023, HttpStatus.UNAUTHORIZED, "error.session_replaced");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    SessionErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
