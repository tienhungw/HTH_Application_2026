package DoAn2026.DeviceService.Service;

import DoAn2026.DeviceService.Configuration.DeviceServiceProperties.DeviceProperties;
import DoAn2026.DeviceService.Utils.DeviceCodeUtils;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Băm mã thiết bị hth-&lt;MAC&gt; bằng HMAC-SHA512 (HS512) để xác nhận khi người dùng ghép nối.
 * <p>
 * Vì sao HMAC có khóa bí mật mà không phải SHA-512 thuần: không gian MAC rất nhỏ (3 byte đầu là mã hãng
 * Espressif, chỉ còn khoảng 2^24 giá trị), lộ database là dò ngược SHA-512 thuần trong vài giây.
 * Không có khóa (chỉ nằm trong biến môi trường) thì không dò được.
 * <p>
 * Vì sao không dùng BCrypt: BCrypt có salt ngẫu nhiên nên không tra cứu theo hash được; HMAC cho cùng kết quả
 * với cùng đầu vào nên tìm thiết bị bằng chỉ mục unique ux_devices_code_hash.
 * <p>
 * CẢNH BÁO: đổi DEVICE_CODE_HMAC_SECRET làm mọi hash đã lưu mất hiệu lực (không ai ghép nối được nữa).
 * Không đổi khóa sau khi đã có thiết bị, trừ khi tính lại toàn bộ device_code_hash.
 */
@Component
public class DeviceCodeHasher {

    private static final String ALGORITHM = "HmacSHA512";
    // Khóa HMAC nên dài ít nhất bằng nửa độ dài đầu ra (512 bit) theo RFC 2104; 32 byte là mức tối thiểu chấp nhận
    static final int MIN_SECRET_BYTES = 32;

    private final SecretKeySpec key;

    public DeviceCodeHasher(DeviceProperties properties) {
        String secret = properties.getCodeHmacSecret();
        byte[] bytes = secret == null ? new byte[0] : secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            // Dừng khởi động thay vì chạy với khóa yếu: hash tạo ra lúc đó sẽ phải tính lại toàn bộ
            throw new IllegalStateException("DEVICE_CODE_HMAC_SECRET (app.device.code-hmac-secret) is missing or shorter than "
                    + MIN_SECRET_BYTES + " bytes. Generate one with: openssl rand -hex 64");
        }
        this.key = new SecretKeySpec(bytes, ALGORITHM);
    }

    /**
     * @param normalizedCode mã đã qua {@link DeviceCodeUtils#normalize(String)}
     * @return hex chữ thường 128 ký tự
     */
    public String hash(String normalizedCode) {
        try {
            // Mac không an toàn đa luồng: tạo mới mỗi lần, chi phí nhỏ so với một request HTTP
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return HexFormat.of().formatHex(mac.doFinal(normalizedCode.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA512 is not available", e);
        }
    }

    // So sánh thời gian hằng để không lộ số ký tự trùng qua thời gian phản hồi
    public boolean matches(String normalizedCode, String storedHash) {
        if (normalizedCode == null || storedHash == null) {
            return false;
        }
        return MessageDigest.isEqual(hash(normalizedCode).getBytes(StandardCharsets.US_ASCII),
                storedHash.getBytes(StandardCharsets.US_ASCII));
    }
}
