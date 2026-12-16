package DoAn2026.UserService.Enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

import java.util.Locale;

/**
 * Ngôn ngữ giao diện. Lưu database và trả JSON dạng mã chữ thường ("vi", "en") cho khớp với Accept-Language.
 */
public enum Language {
    VI("vi"),
    EN("en");

    private final String code;

    Language(String code) {
        this.code = code;
    }

    @JsonValue
    public String getCode() {
        return code;
    }

    // Không phân biệt hoa thường: app gửi "vi", "VI" hay "Vi" đều nhận
    @JsonCreator
    public static Language fromCode(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        for (Language language : values()) {
            if (language.code.equals(normalized)) {
                return language;
            }
        }
        throw new IllegalArgumentException("Unsupported language: " + value);
    }

    // Lưu database dạng "vi"/"en" (ràng buộc ck_profiles_language) thay vì tên enum
    @Converter
    public static class DbConverter implements AttributeConverter<Language, String> {

        @Override
        public String convertToDatabaseColumn(Language attribute) {
            return attribute == null ? null : attribute.getCode();
        }

        @Override
        public Language convertToEntityAttribute(String dbData) {
            return dbData == null ? null : fromCode(dbData);
        }
    }
}
