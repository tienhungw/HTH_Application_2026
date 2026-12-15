package DoAn2026.Common.Utils;

import DoAn2026.Common.Constants.ApiConstants;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Date;

/**
 * Toàn hệ thống dùng LocalDateTime theo giờ Việt Nam (Asia/Ho_Chi_Minh, UTC+7, không có giờ mùa hè).
 * Mọi chỗ lấy "bây giờ" hoặc đổi qua lại với Instant / epoch / Date (JWT, Redis, Cloudinary) đi qua lớp này
 * để không lệch múi giờ dù máy chủ hay đồng hồ được cấu hình múi giờ khác.
 */
public final class TimeUtils {

    public static final ZoneId ZONE = ApiConstants.VIETNAM_ZONE;

    /** 1970-01-01T00:00Z theo giờ Việt Nam (thay cho Instant.EPOCH khi cần mốc "từ trước đến nay"). */
    public static final LocalDateTime EPOCH = LocalDateTime.ofInstant(Instant.EPOCH, ZONE);

    private TimeUtils() {}

    /** Giờ Việt Nam hiện tại theo đồng hồ (đồng hồ múi giờ nào cũng quy về giờ Việt Nam). */
    public static LocalDateTime now(Clock clock) {
        return LocalDateTime.ofInstant(clock.instant(), ZONE);
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    public static LocalDateTime fromInstant(Instant instant) {
        return instant == null ? null : LocalDateTime.ofInstant(instant, ZONE);
    }

    public static Instant toInstant(LocalDateTime time) {
        return time == null ? null : time.atZone(ZONE).toInstant();
    }

    public static LocalDateTime fromEpochMilli(long epochMilli) {
        return fromInstant(Instant.ofEpochMilli(epochMilli));
    }

    public static long toEpochMilli(LocalDateTime time) {
        return toInstant(time).toEpochMilli();
    }

    public static LocalDateTime fromEpochSecond(long epochSecond) {
        return fromInstant(Instant.ofEpochSecond(epochSecond));
    }

    public static long toEpochSecond(LocalDateTime time) {
        return toInstant(time).getEpochSecond();
    }

    public static LocalDateTime fromDate(Date date) {
        return date == null ? null : fromInstant(date.toInstant());
    }

    public static Date toDate(LocalDateTime time) {
        return time == null ? null : Date.from(toInstant(time));
    }

    /** "2026-11-01T03:00:00Z" / "...+07:00" → giờ Việt Nam; chuỗi không có offset hiểu là giờ Việt Nam. */
    public static LocalDateTime parse(String text) {
        try {
            return fromInstant(OffsetDateTime.parse(text).toInstant());
        } catch (DateTimeParseException e) {
            return LocalDateTime.parse(text);
        }
    }

    /** Chuỗi ISO-8601 có offset (vd. 2026-11-27T19:30:00+07:00) cho JSON / Kafka. */
    public static OffsetDateTime toOffset(LocalDateTime time) {
        return time == null ? null : time.atZone(ZONE).toOffsetDateTime();
    }
}
