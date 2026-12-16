package DoAn2026.UserService.Validator;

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
 * Độ dài tính sau khi trim (khớp ràng buộc length(btrim(...)) trong database). Null hợp lệ,
 * để dùng được cho PATCH (null = không đổi); chuỗi chỉ có khoảng trắng thì không hợp lệ.
 */
@Documented
@Constraint(validatedBy = TrimmedLength.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface TrimmedLength {

    String message() default "{validation.size}";

    int min() default 0;

    int max() default Integer.MAX_VALUE;

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<TrimmedLength, String> {

        private int min;
        private int max;

        @Override
        public void initialize(TrimmedLength annotation) {
            this.min = annotation.min();
            this.max = annotation.max();
        }

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            if (value == null) {
                return true;
            }
            int length = value.trim().length();
            return length >= min && length <= max;
        }
    }
}
