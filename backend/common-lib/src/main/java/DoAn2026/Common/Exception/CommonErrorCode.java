package DoAn2026.Common.Exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum CommonErrorCode implements ErrorCode {

    VALIDATION_FAILED(1001, HttpStatus.BAD_REQUEST, "error.validation_failed"),
    UNAUTHENTICATED(1002, HttpStatus.UNAUTHORIZED, "error.unauthenticated"),
    FORBIDDEN(1003, HttpStatus.FORBIDDEN, "error.forbidden"),
    RESOURCE_NOT_FOUND(1004, HttpStatus.NOT_FOUND, "error.not_found"),
    CONFLICT(1005, HttpStatus.CONFLICT, "error.conflict"),
    TOO_MANY_REQUESTS(1006, HttpStatus.TOO_MANY_REQUESTS, "error.too_many_requests"),
    INVALID_INTERNAL_TOKEN(1007, HttpStatus.UNAUTHORIZED, "error.invalid_internal_token"),
    MALFORMED_REQUEST(1008, HttpStatus.BAD_REQUEST, "error.malformed_request"),
    METHOD_NOT_ALLOWED(1009, HttpStatus.METHOD_NOT_ALLOWED, "error.method_not_allowed"),
    INTERNAL_ERROR(1999, HttpStatus.INTERNAL_SERVER_ERROR, "error.internal");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    CommonErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
