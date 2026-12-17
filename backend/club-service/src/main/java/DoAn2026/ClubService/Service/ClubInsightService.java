package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Response.ClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.ClubSuggestionResponse;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Gợi ý CLB cho người dùng hiện tại: có bạn bè là thành viên, hoạt động nhiều gần đây, hoặc CLB công khai đông người.
 */
public interface ClubInsightService {

    List<ClubSuggestionResponse> suggest(int limit);

    // ---------- Thống kê của một CLB ----------
    ClubStatisticsResponse getStatistics(String clubId);

    /**
     * % thành viên hiện tại từng tham gia ít nhất một sự kiện PUBLISHED của CLB, cho nhiều CLB trong một truy vấn
     * (gợi ý CLB dùng lại). CLB chưa có sự kiện hoặc không có trong kết quả = 0.
     */
    Map<String, BigDecimal> participationRates(Collection<String> clubIds);
}
