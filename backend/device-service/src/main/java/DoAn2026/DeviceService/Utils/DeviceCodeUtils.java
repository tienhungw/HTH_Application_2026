package DoAn2026.DeviceService.Utils;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Mã thiết bị: hth- + 12 ký tự hex chữ thường của địa chỉ MAC Wi-Fi (đúng thứ tự byte như router hiển thị),
 * ví dụ MAC 24:6F:28:AB:CD:EF → hth-246f28abcdef. Đây cũng là username, client ID MQTT và là mã người dùng
 * nhập để ghép nối. Mọi đầu vào (API, topic MQTT) đều chuẩn hóa trước khi dùng.
 */
public final class DeviceCodeUtils {
    private DeviceCodeUtils() {}

    public static final String CODE_PREFIX = "hth-";
    public static final String TOPIC_PREFIX = "devices/";
    public static final String TELEMETRY_SUFFIX = "telemetry";
    public static final String STATUS_SUFFIX = "status";

    // Đồng bộ với ck_devices_code_format trong Flyway (V2)
    private static final Pattern CODE_PATTERN = Pattern.compile("^hth-[0-9a-f]{12}$");
    // Người dùng hay chép MAC kèm dấu phân cách: HTH-24:6F:28:AB:CD:EF, hth-24-6f-..., hth-24 6f ...
    private static final Pattern MAC_SEPARATORS = Pattern.compile("[:\\-\\s]");

    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String code = raw.trim().toLowerCase(Locale.ROOT);
        if (code.startsWith(CODE_PREFIX)) {
            code = CODE_PREFIX + MAC_SEPARATORS.matcher(code.substring(CODE_PREFIX.length())).replaceAll("");
        }
        return code;
    }

    public static boolean isValid(String normalizedCode) {
        return normalizedCode != null && CODE_PATTERN.matcher(normalizedCode).matches();
    }

    public static String telemetryTopic(String code) {
        return TOPIC_PREFIX + code + "/" + TELEMETRY_SUFFIX;
    }

    public static String statusTopic(String code) {
        return TOPIC_PREFIX + code + "/" + STATUS_SUFFIX;
    }

    /**
     * Tách devices/{code}/telemetry hoặc devices/{code}/status. Sai dạng thì trả null (bỏ bản tin).
     */
    public static TopicRef parseTopic(String topic) {
        if (topic == null || !topic.startsWith(TOPIC_PREFIX)) {
            return null;
        }
        String[] parts = topic.split("/", -1);
        if (parts.length != 3) {
            return null;
        }
        String code = normalize(parts[1]);
        if (!isValid(code)) {
            return null;
        }
        boolean telemetry = TELEMETRY_SUFFIX.equals(parts[2]);
        if (!telemetry && !STATUS_SUFFIX.equals(parts[2])) {
            return null;
        }
        return new TopicRef(code, telemetry);
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class TopicRef {
        private String deviceCode;
        // true: telemetry, false: status
        private boolean telemetry;
    }
}
