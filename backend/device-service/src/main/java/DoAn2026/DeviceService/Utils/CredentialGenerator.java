package DoAn2026.DeviceService.Utils;

import DoAn2026.DeviceService.Service.DeviceCodeHasher;

import java.security.SecureRandom;
import java.util.Base64;

/**
 * Bí mật duy nhất Device Service sinh ra là mật khẩu MQTT: chỉ nạp vào firmware, Device Service không lưu,
 * Mosquitto tự lưu dạng băm. Người dùng ghép nối bằng mã thiết bị hth-<MAC> (xem DeviceCodeHasher).
 */
public final class CredentialGenerator {
    private CredentialGenerator() {}

    private static final int MQTT_PASSWORD_BYTES = 24;

    private static final SecureRandom RANDOM = new SecureRandom();

    public static String newMqttPassword() {
        byte[] bytes = new byte[MQTT_PASSWORD_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
