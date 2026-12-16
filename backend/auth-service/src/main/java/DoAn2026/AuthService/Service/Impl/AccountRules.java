package DoAn2026.AuthService.Service.Impl;

import DoAn2026.AuthService.Exception.AuthErrorCode;
import DoAn2026.Common.Exception.AppException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Các kiểm tra dùng chung giữa luồng công khai và luồng đã đăng nhập.
 */
final class AccountRules {
    private AccountRules() {}

    // Tên index unique trong V1__init_auth_schema.sql
    private static final String EMAIL_UNIQUE_INDEX = "ux_accounts_email_alive";
    private static final String PHONE_UNIQUE_INDEX = "ux_accounts_phone_alive";

    static void ensurePasswordConfirmed(String password, String confirmation) {
        if (password == null || !password.equals(confirmation)) {
            throw new AppException(AuthErrorCode.PASSWORD_CONFIRMATION_MISMATCH);
        }
    }

    /**
     * Hai request đồng thời cùng vượt qua bước kiểm tra trùng thì database chặn lại bằng unique index;
     * đổi lỗi đó thành mã lỗi nghiệp vụ tương ứng thay vì trả 409 chung chung.
     */
    static RuntimeException translateUniqueViolation(DataIntegrityViolationException ex) {
        String detail = String.valueOf(ex.getMostSpecificCause().getMessage());
        if (detail.contains(EMAIL_UNIQUE_INDEX)) {
            return new AppException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }
        if (detail.contains(PHONE_UNIQUE_INDEX)) {
            return new AppException(AuthErrorCode.PHONE_ALREADY_EXISTS);
        }
        return ex;
    }
}
