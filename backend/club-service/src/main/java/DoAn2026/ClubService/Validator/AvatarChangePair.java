package DoAn2026.ClubService.Validator;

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
 * Luật riêng của avatar CLB (sửa CLB, yêu cầu tạo CLB), dùng cùng @MediaPair: null nghĩa là "không đổi", chuỗi rỗng
 * nghĩa là "xóa ảnh", nên hai trường phải cùng null hoặc cùng có giá trị (kể cả rỗng). @MediaPair đã bắt trường hợp
 * một trường có ảnh còn trường kia trống; validator này chỉ bắt phần còn lại: cả hai trống nhưng một null một rỗng.
 * Lỗi ở avatarPublicId, cùng câu báo lỗi với @MediaPair.
 */
@Documented
@Constraint(validatedBy = AvatarChangePair.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface AvatarChangePair {

    String message() default "{club.validation.avatar_pair}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    interface AvatarFields {
        String getAvatarPublicId();

        String getAvatarUrl();
    }

    class Validator implements ConstraintValidator<AvatarChangePair, AvatarFields> {

        @Override
        public boolean isValid(AvatarFields request, ConstraintValidatorContext context) {
            if (request == null) {
                return true;
            }
            String id = request.getAvatarPublicId();
            String url = request.getAvatarUrl();
            boolean bothBlank = isBlank(id) && isBlank(url);
            if (!bothBlank || (id == null) == (url == null)) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode("avatarPublicId")
                    .addConstraintViolation();
            return false;
        }

        private static boolean isBlank(String value) {
            return value == null || value.isBlank();
        }
    }
}
