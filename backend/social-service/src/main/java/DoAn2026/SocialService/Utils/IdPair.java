package DoAn2026.SocialService.Utils;

/**
 * Sắp thứ tự hai userId thành (low, high) cho bảng theo cặp (friendships, conversations).
 * ID là chuỗi dạng chuẩn chữ thường (Common.Utils.Ids): so sánh chuỗi cho cùng thứ tự với so sánh không dấu từng byte
 * của kiểu uuid trước đây, nên cặp đã lưu không phải sắp lại (IdsTest kiểm tra). Ràng buộc user_low_id &lt; user_high_id
 * trong database so sánh với COLLATE "C" (V2) để không phụ thuộc collation của database.
 */
public final class IdPair {
    private IdPair() {}

    public static int compare(String a, String b) {
        return a.compareTo(b);
    }

    public static String low(String a, String b) {
        return compare(a, b) <= 0 ? a : b;
    }

    public static String high(String a, String b) {
        return compare(a, b) <= 0 ? b : a;
    }
}
