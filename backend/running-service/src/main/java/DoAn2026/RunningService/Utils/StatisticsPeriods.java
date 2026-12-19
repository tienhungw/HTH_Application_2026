package DoAn2026.RunningService.Utils;

import DoAn2026.RunningService.Dto.Response.StatisticsBucketResponse;
import DoAn2026.RunningService.Enums.StatisticsPeriod;
import DoAn2026.RunningService.Repository.RunStatisticsRepository.BucketRow;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Khoảng thời gian và các ô của biểu đồ thống kê, theo giờ Việt Nam (tuần bắt đầu Thứ Hai).
 * Nhãn ô khớp với to_char(date_trunc(...)) trong RunStatisticsRepository.
 */
public final class StatisticsPeriods {
    private StatisticsPeriods() {}

    public static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    @Getter
    @AllArgsConstructor
    public static class Range {
        private final StatisticsPeriod period;
        private final LocalDate startDate;    // gồm
        private final LocalDate endDate;      // không gồm
        private final boolean daily;

        public LocalDateTime from() {
            return startDate.atStartOfDay();
        }

        public LocalDateTime to() {
            return endDate.atStartOfDay();
        }

        // Tham số cho date_trunc và to_char của PostgreSQL
        public String sqlUnit() {
            return daily ? "day" : "month";
        }

        public String sqlFormat() {
            return daily ? "YYYY-MM-DD" : "YYYY-MM";
        }

        public List<String> labels() {
            List<String> labels = new ArrayList<>();
            for (LocalDate d = startDate; d.isBefore(endDate); d = daily ? d.plusDays(1) : d.plusMonths(1)) {
                labels.add((daily ? DAY : MONTH).format(d));
            }
            return labels;
        }
    }

    /**
     * @param firstRunDate ngày (giờ Việt Nam) của buổi tính thành tích đầu tiên, chỉ dùng cho ALL; null nếu chưa có
     */
    public static Range of(StatisticsPeriod period, LocalDate date, LocalDate firstRunDate) {
        return switch (period) {
            case WEEK -> {
                LocalDate start = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                yield new Range(period, start, start.plusWeeks(1), true);
            }
            case MONTH -> {
                LocalDate start = date.withDayOfMonth(1);
                yield new Range(period, start, start.plusMonths(1), true);
            }
            case YEAR -> {
                LocalDate start = date.withDayOfYear(1);
                yield new Range(period, start, start.plusYears(1), false);
            }
            case ALL -> {
                LocalDate first = firstRunDate == null || firstRunDate.isAfter(date) ? date : firstRunDate;
                yield new Range(period, first.withDayOfMonth(1), date.withDayOfMonth(1).plusMonths(1), false);
            }
        };
    }

    // Đủ mọi ô theo thứ tự, ô không có buổi chạy là 0
    public static List<StatisticsBucketResponse> fill(List<String> labels, List<BucketRow> rows) {
        Map<String, BucketRow> byLabel = new HashMap<>();
        for (BucketRow row : rows) {
            byLabel.put(row.getLabel(), row);
        }
        List<StatisticsBucketResponse> buckets = new ArrayList<>(labels.size());
        for (String label : labels) {
            BucketRow row = byLabel.get(label);
            buckets.add(StatisticsBucketResponse.builder()
                    .label(label)
                    .distanceMeters(row == null ? 0 : RunMetrics.round(row.getDistanceM(), 1))
                    .runCount(row == null ? 0 : row.getRunCount())
                    .build());
        }
        return buckets;
    }

    public static LocalDate today(LocalDateTime now) {
        return now.atZone(VIETNAM).toLocalDate();
    }
}
