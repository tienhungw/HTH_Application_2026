package DoAn2026.Common.Validator;

import DoAn2026.Common.Constants.ApiConstants;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDate;
import java.time.Period;

/**
 * Ngày sinh không ở tương lai và tuổi (theo giờ Việt Nam) nằm trong [minAge, maxAge]. Null hợp lệ.
 */
@Documented
@Constraint(validatedBy = ValidDateOfBirth.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidDateOfBirth {

    String message() default "{validation.dob.invalid}";

    int minAge() default 10;

    int maxAge() default 100;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidDateOfBirth, LocalDate> {

        private int minAge;
        private int maxAge;

        @Override
        public void initialize(ValidDateOfBirth annotation) {
            this.minAge = annotation.minAge();
            this.maxAge = annotation.maxAge();
        }

        @Override
        public boolean isValid(LocalDate value, ConstraintValidatorContext context) {
            if (value == null) {
                return true;
            }
            LocalDate today = LocalDate.now(ApiConstants.VIETNAM_ZONE);
            if (value.isAfter(today)) {
                return false;
            }
            int age = Period.between(value, today).getYears();
            return age >= minAge && age <= maxAge;
        }
    }
}
