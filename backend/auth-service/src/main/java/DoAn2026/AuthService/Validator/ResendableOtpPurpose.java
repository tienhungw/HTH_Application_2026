package DoAn2026.AuthService.Validator;

import DoAn2026.AuthService.Enums.OtpPurpose;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * API gửi lại OTP công khai chỉ cho REGISTER và RESET_PASSWORD. CHANGE_EMAIL cần đăng nhập
 * và được gửi lại bằng cách gọi lại API yêu cầu đổi email.
 */
@Documented
@Constraint(validatedBy = ResendableOtpPurpose.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ResendableOtpPurpose {

    String message() default "{validation.otp_purpose.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ResendableOtpPurpose, OtpPurpose> {

        @Override
        public boolean isValid(OtpPurpose value, ConstraintValidatorContext context) {
            return value == null || value == OtpPurpose.REGISTER || value == OtpPurpose.RESET_PASSWORD;
        }
    }
}
