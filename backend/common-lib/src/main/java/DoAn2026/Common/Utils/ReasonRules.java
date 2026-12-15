package DoAn2026.Common.Utils;

import DoAn2026.Common.Exception.FieldValidationException;

/**
 * Lý do của thao tác quản trị / từ chối khi trường reason nằm chung request với action (bắt buộc với action này,
 * tùy chọn với action khác). Cùng luật với ReasonRequest: bỏ khoảng trắng đầu cuối, 5-500 ký tự (500 kiểm tra bằng
 * @Size ở DTO). Lỗi trả ở trường reason, cùng dạng lỗi validation.
 */
public final class ReasonRules {
    private ReasonRules() {}

    public static final int MIN_LENGTH = 5;
    public static final String FIELD = "reason";

    public static String require(String reason) {
        String trimmed = TextUtils.trimToNull(reason);
        if (trimmed == null) {
            throw new FieldValidationException(FIELD, "validation.not_blank");
        }
        if (trimmed.length() < MIN_LENGTH) {
            throw new FieldValidationException(FIELD, "validation.reason_too_short");
        }
        return trimmed;
    }

    // Lý do tùy chọn: rỗng thành null
    public static String optional(String reason) {
        return TextUtils.trimToNull(reason);
    }
}
