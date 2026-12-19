package DoAn2026.RunningService.Validator;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.time.LocalDateTime;

/**
 * from ≤ to khi lọc lịch sử (cả hai tùy chọn). Lỗi gắn vào trường from.
 */
@Documented
@Constraint(validatedBy = ValidTimeRange.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidTimeRange {

    String message() default "{running.validation.time_range}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    interface TimeRange {
        LocalDateTime getFrom();

        LocalDateTime getTo();
    }

    class Validator implements ConstraintValidator<ValidTimeRange, TimeRange> {

        @Override
        public boolean isValid(TimeRange range, ConstraintValidatorContext context) {
            if (range == null || range.getFrom() == null || range.getTo() == null
                    || !range.getFrom().isAfter(range.getTo())) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("from")
                    .addConstraintViolation();
            return false;
        }
    }
}
