package DoAn2026.SocialService.Utils;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Utils.TextUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Nội dung SMS SOS. Không dấu và tối đa 160 ký tự để vừa một tin SMS (có dấu chỉ còn 70 ký tự).
 * Thiếu chỗ thì cắt tên trước: link bản đồ quan trọng hơn tên đầy đủ.
 */
public final class SosMessageBuilder {
    private SosMessageBuilder() {}

    public static final int MAX_LENGTH = 160;
    private static final String PREFIX = "[VataS] ";
    private static final String NOTE_PREFIX = ". Ghi chu: ";
    // Còn ít hơn chừng này ký tự cho ghi chú thì bỏ hẳn, ghi chú bị cắt quá ngắn chỉ gây khó hiểu
    private static final int MIN_NOTE_LENGTH = 10;
    private static final String FALLBACK_NAME = "Nguoi dung";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm").withZone(ApiConstants.VIETNAM_ZONE);

    // Tin đầu tiên: ai, lúc nào, ở đâu
    public static String alert(String displayName, LocalDateTime triggeredAt, Double latitude, Double longitude, String note) {
        String url = mapUrl(latitude, longitude);
        String body = " can tro giup khan cap luc " + timeOf(triggeredAt) + (url == null ? "." : ". Vi tri: " + url);
        String message = PREFIX + fitName(displayName, MAX_LENGTH - PREFIX.length() - body.length()) + body;

        String cleanNote = TextUtils.trimToNull(TextUtils.toAscii(note));
        int room = MAX_LENGTH - message.length() - NOTE_PREFIX.length();
        if (cleanNote != null && room >= Math.min(MIN_NOTE_LENGTH, cleanNote.length())) {
            String fitted = cleanNote.length() <= room ? cleanNote : cleanNote.substring(0, room).trim();
            // Câu đầu đã kết thúc bằng "." khi không có vị trí: không để hai dấu chấm liền nhau
            message = (message.endsWith(".") ? message.substring(0, message.length() - 1) : message) + NOTE_PREFIX + fitted;
        }
        return message;
    }

    // Tin báo đã an toàn sau khi người dùng đóng cảnh báo
    public static String safe(String displayName, LocalDateTime resolvedAt) {
        String body = " da an toan luc " + timeOf(resolvedAt) + ".";
        return PREFIX + fitName(displayName, MAX_LENGTH - PREFIX.length() - body.length()) + body;
    }

    // Tọa độ 6 chữ số thập phân (sai số dưới 1 m); thiếu một trong hai thì không có link
    public static String mapUrl(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            return null;
        }
        return String.format(Locale.ROOT, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude);
    }

    public static String timeOf(LocalDateTime instant) {
        return TIME.format(instant == null ? TimeUtils.now() : instant);
    }

    private static String fitName(String displayName, int maxLength) {
        String name = TextUtils.trimToNull(TextUtils.toAscii(displayName));
        if (name == null) {
            name = FALLBACK_NAME;
        }
        return name.length() <= maxLength ? name : name.substring(0, Math.max(maxLength, 1)).trim();
    }
}
