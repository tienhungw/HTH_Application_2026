package DoAn2026.Common.Validator;

import DoAn2026.Common.Utils.Ids;
import com.fasterxml.jackson.annotation.JacksonAnnotationsInside;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.io.IOException;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * ID chuỗi (dạng chuẩn 36 ký tự, xem Ids) nhận từ bên ngoài. null hợp lệ (kết hợp @NotNull khi bắt buộc). Giữ đúng
 * phản hồi lỗi như khi tham số còn là kiểu ID riêng:
 * <ul>
 *   <li>@PathVariable / @RequestParam / @RequestHeader: Spring kiểm tra (method validation) → 400, code 1001,
 *       errors {tên tham số: "Giá trị không đúng kiểu dữ liệu"}. Giá trị đã được IdBindingAdvice cắt khoảng trắng và
 *       đổi chữ thường trước đó.</li>
 *   <li>Trường của body JSON: Jackson đọc bằng {@link Deserializer} (gắn sẵn qua @JacksonAnnotationsInside): chuẩn hóa,
 *       sai định dạng thì lỗi đọc JSON → 400, code 1008 như trước. Chuỗi rỗng → null.</li>
 * </ul>
 * Danh sách ID trong body: {@code List<@ValidId String>} kèm {@code @JsonDeserialize(contentUsing = ValidId.Deserializer.class)}.
 */
@Documented
@Constraint(validatedBy = ValidId.Validator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.TYPE_USE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@JacksonAnnotationsInside
@JsonDeserialize(using = ValidId.Deserializer.class)
public @interface ValidId {

    String message() default "{validation.type_mismatch}";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<ValidId, String> {

        @Override
        public boolean isValid(String value, ConstraintValidatorContext context) {
            return value == null || Ids.isValid(value);
        }
    }

    /**
     * Cắt khoảng trắng, chuỗi rỗng thành null, giá trị không phải chuỗi hoặc sai định dạng là lỗi đọc JSON (như
     * Jackson đọc kiểu ID riêng trước đây). Trả dạng chuẩn chữ thường.
     */
    class Deserializer extends StdScalarDeserializer<String> {

        public Deserializer() {
            super(String.class);
        }

        @Override
        public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            if (!p.hasToken(JsonToken.VALUE_STRING)) {
                return (String) ctxt.handleUnexpectedToken(String.class, p);
            }
            String text = p.getText().trim();
            if (text.isEmpty()) {
                return null;
            }
            if (!Ids.isValid(text)) {
                return (String) ctxt.handleWeirdStringValue(String.class, text, "not a valid id");
            }
            return Ids.normalize(text);
        }
    }
}
