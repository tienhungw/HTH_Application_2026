package DoAn2026.Common.Exception;

import lombok.Getter;

import java.util.Map;

/**
 * Exception nghiệp vụ duy nhất của hệ thống. GlobalExceptionHandler đổi thành ApiResponse.
 */
@Getter
public class AppException extends RuntimeException {

    private final ErrorCode errorCode;
    // Tham số chèn vào message, ví dụ số giây phải chờ
    private final Object[] args;
    // Dữ liệu bổ sung, trả về trong trường result
    private final Map<String, Object> details;

    public AppException(ErrorCode errorCode) {
        this(errorCode, null, null);
    }

    public AppException(ErrorCode errorCode, Object... args) {
        this(errorCode, args, null);
    }

    public AppException(ErrorCode errorCode, Object[] args, Map<String, Object> details) {
        super(errorCode.getMessageKey());
        this.errorCode = errorCode;
        this.args = args;
        this.details = details;
    }
}
