package DoAn2026.Common.Validator;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import org.springframework.beans.BeanWrapperImpl;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * publicId và url của một ảnh Cloudinary phải đi cặp: thiếu một trong hai thì không xóa được ảnh về sau
 * (ràng buộc ck_*_pair trong database). Chuỗi rỗng coi như không có. Lỗi gắn vào trường còn thiếu. Đúng cloud, đúng
 * thư mục kiểm tra ở service. Luật thêm chỉ một nơi cần (ví dụ phân biệt null với chuỗi rỗng) đặt thành validator riêng
 * ở service đó, không thêm cờ vào đây.
 */
@Documented
@Constraint(validatedBy = MediaPair.Validator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface MediaPair {

    // Key i18n của từng nơi dùng, dạng {<service>.validation.<tên ảnh>_pair}
    String message();

    // Tên thuộc tính publicId, ví dụ "avatarPublicId"
    String idField();

    // Tên thuộc tính url, ví dụ "avatarUrl"
    String urlField();

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<MediaPair, Object> {

        private String idField;
        private String urlField;

        @Override
        public void initialize(MediaPair annotation) {
            this.idField = annotation.idField();
            this.urlField = annotation.urlField();
        }

        @Override
        public boolean isValid(Object request, ConstraintValidatorContext context) {
            if (request == null) {
                return true;
            }
            BeanWrapperImpl bean = new BeanWrapperImpl(request);
            Object id = bean.getPropertyValue(idField);
            Object url = bean.getPropertyValue(urlField);
            if (isBlank(id) == isBlank(url)) {
                return true;
            }
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
                    .addPropertyNode(isBlank(id) ? idField : urlField)
                    .addConstraintViolation();
            return false;
        }

        private static boolean isBlank(Object value) {
            return value == null || value.toString().isBlank();
        }
    }
}
