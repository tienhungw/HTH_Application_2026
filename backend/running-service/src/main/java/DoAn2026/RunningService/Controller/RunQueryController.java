package DoAn2026.RunningService.Controller;

import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.RunningService.Dto.Request.RunHistoryQuery;
import DoAn2026.RunningService.Dto.Response.HeartRateSeriesResponse;
import DoAn2026.RunningService.Dto.Response.HomeSummaryResponse;
import DoAn2026.RunningService.Dto.Response.RunDetailResponse;
import DoAn2026.RunningService.Dto.Response.RunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Service.RunQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/**
 * Phần đọc của người dùng: lịch sử, chi tiết, biểu đồ nhịp tim, trang chủ, thống kê. GET /runs/home, /runs/statistics,
 * /runs/current là đường dẫn cố định nên Spring ưu tiên hơn GET /runs/{runId}; runId còn có @ValidId (test ở
 * RunControllerRoutingTest).
 */
@RestController
@RequestMapping("/api/v1/runs")
@RequiredArgsConstructor
public class RunQueryController {

    static final String TAG = "Lịch sử và thống kê";
    static final String TAG_DESCRIPTION = "Lịch sử, chi tiết buổi chạy, biểu đồ nhịp tim, trang chủ, thống kê cá nhân. "
            + "Chỉ buổi đủ điều kiện thành tích mới tính vào trang chủ và thống kê";

    private final RunQueryService queryService;
    private final MessageTranslator translator;

    @GetMapping
    @Tag(name = TAG, description = TAG_DESCRIPTION)
    @Operation(summary = "Lịch sử chạy",
            description = "Các buổi đã kết thúc của tôi, mới nhất trước. Lọc theo thời điểm bắt đầu from–to (tùy chọn).")
    public ApiResponse<PageResponse<RunSummaryResponse>> history(@Valid @ParameterObject RunHistoryQuery query) {
        return ApiResponse.success(queryService.list(SecurityUtils.getCurrentUserId(), query),
                translator.get("running.history.success"));
    }

    @GetMapping("/{runId}")
    @Tag(name = TAG, description = TAG_DESCRIPTION)
    @Operation(summary = "Chi tiết buổi chạy",
            description = "Tóm tắt, tuyến, đường đã chạy (GeoJSON), thời gian từng km, dòng thời gian trạng thái. "
                    + "Buổi của người khác: 7001.")
    public ApiResponse<RunDetailResponse> detail(@PathVariable @ValidId String runId) {
        return ApiResponse.success(queryService.detail(SecurityUtils.getCurrentUserId(), runId),
                translator.get("running.detail.success"));
    }

    @GetMapping("/{runId}/heart-rate")
    @Tag(name = TAG, description = TAG_DESCRIPTION)
    @Operation(summary = "Biểu đồ nhịp tim",
            description = "Ngưỡng, trung bình, tối đa, các mẫu (rút gọn tối đa 600 điểm) và các lần cảnh báo.")
    public ApiResponse<HeartRateSeriesResponse> heartRate(@PathVariable @ValidId String runId) {
        return ApiResponse.success(queryService.heartRateSeries(SecurityUtils.getCurrentUserId(), runId),
                translator.get("running.heart_rate.success"));
    }

    @GetMapping("/home")
    @Tag(name = TAG, description = TAG_DESCRIPTION)
    @Operation(summary = "Trang chủ",
            description = "Tổng quãng đường, số buổi, quãng đường tuần này (từ Thứ Hai), lần chạy gần nhất kèm bản đồ nhỏ. "
                    + "Chỉ tính buổi đủ điều kiện thành tích.")
    public ApiResponse<HomeSummaryResponse> home() {
        return ApiResponse.success(queryService.home(SecurityUtils.getCurrentUserId()),
                translator.get("running.home.success"));
    }

    @GetMapping("/statistics")
    @Tag(name = TAG, description = TAG_DESCRIPTION)
    @Operation(summary = "Thống kê cá nhân",
            description = "period = WEEK | MONTH | YEAR | ALL; date thuộc khoảng cần xem (mặc định hôm nay, giờ Việt Nam). "
                    + "Ô theo ngày (WEEK, MONTH) hoặc theo tháng (YEAR, ALL), đủ cả ô trống. Sai khoảng: 7013.")
    public ApiResponse<RunStatisticsResponse> statistics(
            @Parameter(description = "WEEK, MONTH, YEAR hoặc ALL") @RequestParam(defaultValue = "WEEK") String period,
            @Parameter(description = "yyyy-MM-dd, không ở tương lai")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.success(queryService.statistics(SecurityUtils.getCurrentUserId(), period, date),
                translator.get("running.statistics.success"));
    }
}
