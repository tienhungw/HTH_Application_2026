package DoAn2026.AuthService.Utils;

import DoAn2026.Common.Utils.ContactUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.regex.Pattern;

/**
 * Người dùng đăng nhập bằng email hoặc số điện thoại trong cùng một ô "identifier".
 * Chứa '@' thì coi là email, ngược lại chuẩn hóa như số điện thoại.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LoginIdentifier {

    // Đồng bộ với ck_accounts_email_format trong Flyway
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private boolean email;
    // Giá trị đã chuẩn hóa, dùng trực tiếp để truy vấn
    private String value;

    /**
     * @return null nếu không phải email hợp lệ cũng không phải số điện thoại Việt Nam hợp lệ
     */
    public static LoginIdentifier parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        if (raw.contains("@")) {
            String normalized = ContactUtils.normalizeEmail(raw);
            return EMAIL_PATTERN.matcher(normalized).matches() ? new LoginIdentifier(true, normalized) : null;
        }
        String phone = ContactUtils.normalizePhone(raw.trim());
        return ContactUtils.isValidPhone(phone) ? new LoginIdentifier(false, phone) : null;
    }
}
