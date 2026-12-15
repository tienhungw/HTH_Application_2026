package DoAn2026.Common.Utils;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Xử lý chuỗi dùng chung cho User, Social, Club: chuẩn hóa từ khóa tìm kiếm, chuẩn hóa tên, che số điện thoại,
 * bỏ dấu tiếng Việt cho SMS, cắt ngắn văn bản.
 */
public final class TextUtils {
    private TextUtils() {}

    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern SPACES = Pattern.compile("\\s+");

    public static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    // "  Hà   Nội  Runners " -> "Hà Nội Runners": tên trông giống nhau thì coi là trùng
    public static String normalizeName(String value) {
        return value == null ? null : SPACES.matcher(value.trim()).replaceAll(" ");
    }

    // Khóa so trùng tên, khớp với index lower(btrim(name)) trong database
    public static String nameKey(String name) {
        return normalizeName(name).toLowerCase(Locale.ROOT);
    }

    /**
     * Mẫu LIKE không phân biệt hoa thường; escape % và _ để từ khóa "a_b" không khớp mọi chuỗi "aXb".
     * Từ khóa rỗng trả "%" (khớp tất cả) thay vì null: tham số null trong JPQL dễ lỗi kiểu dữ liệu trên PostgreSQL.
     */
    public static String likePattern(String keyword) {
        String trimmed = trimToNull(keyword);
        if (trimmed == null) {
            return "%";
        }
        String escaped = trimmed.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    // +84912345678 -> 0912***678: đủ để người dùng nhận ra số mà không lộ toàn bộ
    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return "***";
        }
        String local = phone.startsWith("+84") ? "0" + phone.substring(3) : phone;
        if (local.length() < 7) {
            return "***";
        }
        return local.substring(0, 4) + "***" + local.substring(local.length() - 3);
    }

    // SMS không dấu: một tin chứa được 160 ký tự (có dấu chỉ còn 70) và tránh lỗi mã hóa ở nhà mạng
    public static String toAscii(String value) {
        if (value == null) {
            return "";
        }
        String noMarks = DIACRITICS.matcher(Normalizer.normalize(value, Normalizer.Form.NFD)).replaceAll("");
        return noMarks.replace('đ', 'd').replace('Đ', 'D');
    }

    /**
     * Đoạn xem trước (thông báo, tin nhắn): bỏ khoảng trắng đầu cuối, quá dài thì cắt và thêm "…"; null thành "".
     */
    public static String preview(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= maxLength ? trimmed : trimmed.substring(0, maxLength - 1) + "…";
    }

    /**
     * Cắt chuỗi về tối đa maxLength ký tự (quá dài thì thêm "…"), giữ nguyên null và khoảng trắng.
     * Khác preview: dùng khi lưu dữ liệu (tên, mô tả rút gọn), null phải giữ là null.
     */
    public static String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength - 1) + "…";
    }
}
