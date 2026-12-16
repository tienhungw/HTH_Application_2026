package DoAn2026.AuthService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của Auth Service (dải 2xxx). Message nằm trong i18n/messages_*.properties.
 */
@Getter
public enum AuthErrorCode implements ErrorCode {

    EMAIL_ALREADY_EXISTS(2001, HttpStatus.CONFLICT, "auth.error.email_already_exists"),
    PHONE_ALREADY_EXISTS(2002, HttpStatus.CONFLICT, "auth.error.phone_already_exists"),
    INVALID_CREDENTIALS(2003, HttpStatus.UNAUTHORIZED, "auth.error.invalid_credentials"),
    ACCOUNT_NOT_VERIFIED(2004, HttpStatus.FORBIDDEN, "auth.error.account_not_verified"),
    ACCOUNT_LOCKED(2005, HttpStatus.FORBIDDEN, "auth.error.account_locked"),
    LOGIN_TEMPORARILY_LOCKED(2006, HttpStatus.TOO_MANY_REQUESTS, "auth.error.login_temporarily_locked"),
    OTP_INVALID(2007, HttpStatus.BAD_REQUEST, "auth.error.otp_invalid"),
    OTP_EXPIRED_OR_NOT_FOUND(2008, HttpStatus.BAD_REQUEST, "auth.error.otp_expired_or_not_found"),
    OTP_TOO_MANY_ATTEMPTS(2009, HttpStatus.BAD_REQUEST, "auth.error.otp_too_many_attempts"),
    OTP_RESEND_TOO_SOON(2010, HttpStatus.TOO_MANY_REQUESTS, "auth.error.otp_resend_too_soon"),
    REFRESH_TOKEN_INVALID(2011, HttpStatus.UNAUTHORIZED, "auth.error.refresh_token_invalid"),
    RESET_TOKEN_INVALID(2012, HttpStatus.BAD_REQUEST, "auth.error.reset_token_invalid"),
    PASSWORD_CONFIRMATION_MISMATCH(2013, HttpStatus.BAD_REQUEST, "auth.error.password_confirmation_mismatch"),
    CURRENT_PASSWORD_INCORRECT(2014, HttpStatus.BAD_REQUEST, "auth.error.current_password_incorrect"),
    NEW_PASSWORD_SAME_AS_OLD(2015, HttpStatus.BAD_REQUEST, "auth.error.new_password_same_as_old"),
    ACCOUNT_NOT_FOUND(2016, HttpStatus.NOT_FOUND, "auth.error.account_not_found"),
    ACCOUNT_ALREADY_VERIFIED(2017, HttpStatus.CONFLICT, "auth.error.account_already_verified"),
    CANNOT_MODIFY_ADMIN(2018, HttpStatus.FORBIDDEN, "auth.error.cannot_modify_admin"),
    INVALID_STATUS_TRANSITION(2019, HttpStatus.CONFLICT, "auth.error.invalid_status_transition"),
    EMAIL_SAME_AS_CURRENT(2020, HttpStatus.BAD_REQUEST, "auth.error.email_same_as_current"),
    PHONE_SAME_AS_CURRENT(2021, HttpStatus.BAD_REQUEST, "auth.error.phone_same_as_current"),
    NO_PENDING_EMAIL_CHANGE(2022, HttpStatus.BAD_REQUEST, "auth.error.no_pending_email_change"),
    // 2023 là SESSION_REPLACED (common-lib SessionErrorCode)
    SOCIAL_PROVIDER_DISABLED(2024, HttpStatus.SERVICE_UNAVAILABLE, "auth.error.social_provider_disabled"),
    SOCIAL_TOKEN_INVALID(2025, HttpStatus.UNAUTHORIZED, "auth.error.social_token_invalid"),
    SOCIAL_PROVIDER_UNAVAILABLE(2026, HttpStatus.SERVICE_UNAVAILABLE, "auth.error.social_provider_unavailable"),
    SOCIAL_EMAIL_REQUIRED(2027, HttpStatus.BAD_REQUEST, "auth.error.social_email_required"),
    SOCIAL_LINK_REQUIRED(2028, HttpStatus.CONFLICT, "auth.error.social_link_required"),
    SOCIAL_IDENTITY_IN_USE(2029, HttpStatus.CONFLICT, "auth.error.social_identity_in_use"),
    SOCIAL_PROVIDER_ALREADY_LINKED(2030, HttpStatus.CONFLICT, "auth.error.social_provider_already_linked"),
    SOCIAL_PROVIDER_NOT_LINKED(2031, HttpStatus.NOT_FOUND, "auth.error.social_provider_not_linked"),
    LAST_LOGIN_METHOD(2032, HttpStatus.CONFLICT, "auth.error.last_login_method"),
    REAUTHENTICATION_REQUIRED(2033, HttpStatus.BAD_REQUEST, "auth.error.reauthentication_required"),
    SOCIAL_IDENTITY_MISMATCH(2034, HttpStatus.FORBIDDEN, "auth.error.social_identity_mismatch");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    AuthErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
