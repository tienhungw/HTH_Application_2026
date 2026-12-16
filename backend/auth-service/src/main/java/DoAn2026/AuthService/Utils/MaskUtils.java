package DoAn2026.AuthService.Utils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Che bớt email khi trả về cho client (ví dụ ng***@gmail.com): đủ để người dùng nhận ra
 * hộp thư của mình nhưng không lộ toàn bộ địa chỉ.
 */
public final class MaskUtils {
    private MaskUtils() {}

    private static final String MASK = "***";
    private static final String FAKE_DOMAIN = "@gmail.com";
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";

    public static String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        if (at <= 0) {
            return MASK;
        }
        String local = email.substring(0, at);
        int visible = local.length() <= 2 ? 1 : 2;
        return local.substring(0, visible) + MASK + email.substring(at);
    }

    /**
     * Email che giả cho luồng chống dò tài khoản khi người dùng nhập số điện thoại không tồn tại.
     * Sinh từ hash của đầu vào nên cùng một số luôn cho cùng một kết quả, trông như email thật.
     */
    public static String fakeMaskedEmail(String seed) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(seed.getBytes(StandardCharsets.UTF_8));
            char first = LETTERS.charAt(Math.floorMod(digest[0], LETTERS.length()));
            char second = LETTERS.charAt(Math.floorMod(digest[1], LETTERS.length()));
            return "" + first + second + MASK + FAKE_DOMAIN;
        } catch (NoSuchAlgorithmException e) {
            return MASK + FAKE_DOMAIN;
        }
    }
}
