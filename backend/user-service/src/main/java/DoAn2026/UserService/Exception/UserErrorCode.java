package DoAn2026.UserService.Exception;

import DoAn2026.Common.Exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Mã lỗi riêng của User Service (dải 3xxx). Message nằm trong i18n/messages_*.properties.
 */
@Getter
public enum UserErrorCode implements ErrorCode {

    PROFILE_NOT_READY(3001, HttpStatus.NOT_FOUND, "user.error.profile_not_ready"),
    ONBOARDING_ALREADY_COMPLETED(3002, HttpStatus.CONFLICT, "user.error.onboarding_already_completed"),
    ONBOARDING_REQUIRED(3003, HttpStatus.FORBIDDEN, "user.error.onboarding_required"),
    MEDICAL_CONDITION_INVALID(3004, HttpStatus.BAD_REQUEST, "user.error.medical_condition_invalid"),
    MEDICAL_CONDITION_INCONSISTENT(3005, HttpStatus.BAD_REQUEST, "user.error.medical_condition_inconsistent"),
    EMERGENCY_CONTACT_NOT_FOUND(3006, HttpStatus.NOT_FOUND, "user.error.emergency_contact_not_found"),
    EMERGENCY_CONTACT_LIMIT_EXCEEDED(3007, HttpStatus.BAD_REQUEST, "user.error.emergency_contact_limit_exceeded"),
    EMERGENCY_CONTACT_DUPLICATE_PHONE(3008, HttpStatus.CONFLICT, "user.error.emergency_contact_duplicate_phone"),
    EMERGENCY_CONTACT_DEFAULT_INVALID(3009, HttpStatus.BAD_REQUEST, "user.error.emergency_contact_default_invalid"),
    CANNOT_DELETE_LAST_CONTACT(3010, HttpStatus.BAD_REQUEST, "user.error.cannot_delete_last_contact"),
    CANNOT_DELETE_DEFAULT_CONTACT(3011, HttpStatus.BAD_REQUEST, "user.error.cannot_delete_default_contact"),
    EMERGENCY_CONTACT_SAME_AS_OWN_PHONE(3012, HttpStatus.BAD_REQUEST, "user.error.emergency_contact_same_as_own_phone"),
    INVALID_AVATAR(3013, HttpStatus.BAD_REQUEST, "user.error.invalid_avatar"),
    USER_NOT_FOUND(3014, HttpStatus.NOT_FOUND, "user.error.user_not_found"),
    HEALTH_PROFILE_NOT_FOUND(3015, HttpStatus.NOT_FOUND, "user.error.health_profile_not_found"),
    NO_FIELDS_TO_UPDATE(3016, HttpStatus.BAD_REQUEST, "user.error.no_fields_to_update");

    private final int code;
    private final HttpStatus httpStatus;
    private final String messageKey;

    UserErrorCode(int code, HttpStatus httpStatus, String messageKey) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.messageKey = messageKey;
    }
}
