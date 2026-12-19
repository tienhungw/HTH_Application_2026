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

/**
 * latitude và longitude đi cặp: chỉ một tọa độ thì không tạo được link bản đồ trong SMS SOS (ck_sos_coords).
 * Khoảng giá trị kiểm tra bằng @DecimalMin/@DecimalMax trên từng trường. Lỗi gắn vào trường còn thiếu.
 */
@Documented
@Constraint(validatedBy = CoordinatePair.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface CoordinatePair {

    String message() default "{running.validation.coordinate_pair}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    interface CoordinateFields {
        Double getLatitude();

        Double getLongitude();
    }

    class Validator implements ConstraintValidator<CoordinatePair, CoordinateFields> {

        @Override
        public boolean isValid(CoordinateFields request, ConstraintValidatorContext context) {
            if (request == null || (request.getLatitude() == null) == (request.getLongitude() == null)) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode(request.getLatitude() == null ? "latitude" : "longitude")
                    .addConstraintViolation();
            return false;
        }
    }
}
