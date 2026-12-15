package DoAn2026.Common.Utils;

import DoAn2026.Common.Exception.FieldValidationException;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Nơi duy nhất trong mã nguồn (src/main) dùng java.util.UUID. ID chuỗi của hệ thống là UUID dạng chuẩn 36 ký tự, chữ
 * thường, có gạch nối (cột VARCHAR(36)); giá trị y như khi còn dùng kiểu UUID nên JSON, Kafka, Redis, JWT không đổi.
 * <p>
 * Thứ tự: so sánh hai ID chuẩn bằng String.compareTo cho cùng kết quả với so sánh không dấu từng bit của UUID (chữ số
 * hex cố định độ dài, gạch nối cùng vị trí), tức cùng thứ tự với kiểu uuid của PostgreSQL.
 */
public final class Ids {
    private Ids() {}

    public static final int LENGTH = 36;
    // ID không bao giờ được sinh ra (thay new UUID(0, 0)): giá trị giữ chỗ khi SQL cần một danh sách / tham số khác rỗng
    public static final String NIL = "00000000-0000-0000-0000-000000000000";
    private static final Pattern FORMAT =
            Pattern.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    private static final String TYPE_MISMATCH = "validation.type_mismatch";

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    /**
     * Đúng dạng UUID chuẩn 36 ký tự (không phân biệt hoa thường, không có khoảng trắng).
     */
    public static boolean isValid(String id) {
        return id != null && FORMAT.matcher(id).matches();
    }

    /**
     * Cắt khoảng trắng, đổi sang chữ thường; sai định dạng ném IllegalArgumentException (dùng cho dữ liệu nội bộ:
     * JWT, header do gateway đặt, khóa Redis).
     */
    public static String normalize(String id) {
        String trimmed = id == null ? null : id.trim();
        if (!isValid(trimmed)) {
            throw new IllegalArgumentException("Not a valid id: " + id);
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    /**
     * Như normalize(id) nhưng sai định dạng ném lỗi validation ở trường field (400, code 1001, cùng câu báo lỗi với
     * tham số sai kiểu trước đây).
     */
    public static String normalize(String id, String field) {
        try {
            return normalize(id);
        } catch (IllegalArgumentException e) {
            throw new FieldValidationException(field, TYPE_MISMATCH);
        }
    }

    /**
     * Có dạng ID (sau khi cắt khoảng trắng) thì trả dạng chuẩn, không thì trả nguyên giá trị. Dùng ở biên nhận dữ liệu
     * trước khi kiểm tra: giá trị sai vẫn được giữ để validator báo lỗi.
     */
    public static String normalizeIfValid(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return isValid(trimmed) ? trimmed.toLowerCase(Locale.ROOT) : value;
    }
}
