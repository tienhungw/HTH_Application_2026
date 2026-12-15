package DoAn2026.Common.Exception;

import lombok.Getter;

/**
 * Lỗi validation của một trường chỉ kiểm tra được ở service (ví dụ tên xác nhận phải trùng tên CLB trong database).
 * GlobalExceptionHandler trả mã 1001 với errors = {field: message}, giống lỗi của @Valid để app xử lý một kiểu.
 */
@Getter
public class FieldValidationException extends RuntimeException {

    private final String field;
    private final String messageKey;

    public FieldValidationException(String field, String messageKey) {
        super(field + ": " + messageKey);
        this.field = field;
        this.messageKey = messageKey;
    }
}
