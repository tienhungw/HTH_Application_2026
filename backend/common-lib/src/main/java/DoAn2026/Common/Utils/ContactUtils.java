package DoAn2026.Common.Utils;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa email và số điện thoại Việt Nam (+84xxxxxxxxx) trước khi lưu và so sánh.
 */
public final class ContactUtils {
    private ContactUtils() {}

    private static final Pattern VALID_PHONE = Pattern.compile("^\\+84(3|5|7|8|9)[0-9]{8}$");
    private static final Pattern PHONE_SEPARATORS = Pattern.compile("[\\s.\\-]");

    public static String normalizeEmail(String raw) {
        return raw == null ? null : raw.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizePhone(String raw) {
        if (raw == null) {
            return null;
        }
        String phone = PHONE_SEPARATORS.matcher(raw).replaceAll("");
        if (phone.startsWith("+84")) {
            return phone;
        }
        if (phone.startsWith("84")) {
            return "+" + phone;
        }
        if (phone.startsWith("0")) {
            return "+84" + phone.substring(1);
        }
        return phone;
    }

    public static boolean isValidPhone(String normalizedPhone) {
        return normalizedPhone != null && VALID_PHONE.matcher(normalizedPhone).matches();
    }
}
