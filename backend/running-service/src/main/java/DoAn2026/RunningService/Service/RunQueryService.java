package DoAn2026.RunningService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.RunningService.Dto.Request.RunHistoryQuery;
import DoAn2026.RunningService.Dto.Response.PaceProfileResponse;
import DoAn2026.RunningService.Dto.Response.RunDetailResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Dto.Response.ShareSummaryResponse;
import DoAn2026.RunningService.Dto.Response.AdminRunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.HeartRateSeriesResponse;
import DoAn2026.RunningService.Dto.Response.HomeSummaryResponse;
import DoAn2026.RunningService.Dto.Response.RunStatisticsResponse;

import java.time.LocalDate;

/**
 * Toàn bộ phần đọc của running-service: lịch sử, chi tiết, biểu đồ nhịp tim, trang chủ, thống kê cá nhân và admin,
 * tóm tắt chia sẻ (social), hồ sơ tốc độ (route). Chỉ buổi FINISHED và counted mới tính là thành tích.
 */
public interface RunQueryService {

    HeartRateSeriesResponse heartRateSeries(String userId, String runId);

    HomeSummaryResponse home(String userId);

    RunStatisticsResponse statistics(String userId, String period, LocalDate date);

    AdminRunStatisticsResponse adminStatistics();

    // ---------- Lịch sử, chi tiết buổi chạy ----------
    PageResponse<RunSummaryResponse> list(String userId, RunHistoryQuery query);

    RunDetailResponse detail(String userId, String runId);

    // ---------- API nội bộ: tóm tắt chia sẻ (social), hồ sơ tốc độ (route) ----------
    ShareSummaryResponse shareSummary(String runId, String requesterId);

    PaceProfileResponse paceProfile(String userId);
}
