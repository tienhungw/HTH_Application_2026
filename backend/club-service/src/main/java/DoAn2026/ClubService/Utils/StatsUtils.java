package DoAn2026.ClubService.Utils;

import DoAn2026.ClubService.Repository.ClubStatisticsRepository.LabelCount;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.MonthlyCountResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chuẩn hóa kết quả GROUP BY cho trang thống kê: đủ mọi khóa (0 khi không có dòng) và đủ mọi tháng,
 * để app vẽ biểu đồ không phải tự bù khóa thiếu.
 */
public final class StatsUtils {
    private StatsUtils() {}

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("yyyy-MM");

    // Map theo thứ tự khai báo của enum; khóa không có trong kết quả = 0
    public static <E extends Enum<E>> Map<String, Long> countsByKey(E[] keys, List<LabelCount> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (E key : keys) {
            result.put(key.name(), 0L);
        }
        for (LabelCount row : rows) {
            result.merge(row.getLabel(), row.getTotal().longValue(), Long::sum);
        }
        return result;
    }

    // Tháng đầu tiên (giờ Việt Nam) của khoảng `months` tháng tính cả tháng hiện tại
    public static LocalDateTime monthsAgoStart(int months, LocalDateTime now) {
        YearMonth first = YearMonth.from(now.atZone(ApiConstants.VIETNAM_ZONE)).minusMonths(months - 1L);
        return first.atDay(1).atStartOfDay();
    }

    // Đủ `months` tháng, cũ -> mới; tháng không có dòng = 0
    public static List<MonthlyCountResponse> lastMonths(int months, LocalDateTime now, List<LabelCount> rows) {
        Map<String, Long> counts = new HashMap<>();
        rows.forEach(r -> counts.put(r.getLabel(), r.getTotal().longValue()));
        YearMonth first = YearMonth.from(now.atZone(ApiConstants.VIETNAM_ZONE)).minusMonths(months - 1L);
        List<MonthlyCountResponse> result = new ArrayList<>(months);
        for (int i = 0; i < months; i++) {
            String month = first.plusMonths(i).format(MONTH);
            result.add(new MonthlyCountResponse(month, counts.getOrDefault(month, 0L)));
        }
        return result;
    }

    // Phần trăm, 2 chữ số thập phân; mẫu số 0 thì 0
    public static BigDecimal percent(long part, long whole) {
        if (whole <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return BigDecimal.valueOf(part * 100L).divide(BigDecimal.valueOf(whole), 2, RoundingMode.HALF_UP);
    }
}
