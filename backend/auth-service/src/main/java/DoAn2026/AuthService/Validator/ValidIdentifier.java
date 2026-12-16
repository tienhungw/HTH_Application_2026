package DoAn2026.AuthService.Validator;

import DoAn2026.AuthService.Utils.LoginIdentifier;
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
 * Email hợp lệ hoặc số điện thoại Việt Nam hợp lệ. Null/blank được coi là hợp lệ (để @NotBlank xử lý).
 */
@Documented
@Constraint(validatedBy = ValidIdentifier.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidIdentifier {

    String message() default "{validation.identifier.invalid}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidIdentifier, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || value.isBlank() || LoginIdentifier.parse(value) != null;
        }
    }
}
