package DoAn2026.ClubService.Utils;

import DoAn2026.Common.Constants.ApiConstants;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

/**
 * Tính lịch tập lặp lại hằng tuần. Giờ tập là giờ Việt Nam (server chạy UTC).
 */
public final class ScheduleUtils {
    private ScheduleUtils() {}

    public static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /**
     * Lần diễn ra kế tiếp tính từ now: cùng ngày trong tuần mà chưa tới giờ thì là hôm nay,
     * đã tới hoặc qua giờ thì là tuần sau.
     *
     * @param dayOfWeek 1 = Thứ Hai ... 7 = Chủ Nhật (ISO-8601)
     */
    public static LocalDateTime nextOccurrence(int dayOfWeek, LocalTime startTime, LocalDateTime now) {
        ZonedDateTime local = now.atZone(ApiConstants.VIETNAM_ZONE);
        ZonedDateTime candidate = local.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(dayOfWeek)))
                .with(startTime.withSecond(0).withNano(0));
        if (!candidate.isAfter(local)) {
            candidate = candidate.plusWeeks(1);
        }
        return candidate.toLocalDateTime();
    }

    public static LocalTime parseTime(String hhmm) {
        return LocalTime.parse(hhmm, TIME);
    }
}
