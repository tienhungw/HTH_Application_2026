package DoAn2026.RunningService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Security.SecurityUtils;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.RunningService.Client.SocialClient;
import DoAn2026.RunningService.Dto.Request.RunHistoryQuery;
import DoAn2026.RunningService.Dto.Response.HeartRateSeriesResponse;
import DoAn2026.RunningService.Dto.Response.RunDetailResponse;
import DoAn2026.RunningService.Dto.Response.RunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Exception.RunningErrorCode;
import DoAn2026.RunningService.Service.RunQueryService;
import io.swagger.v3.oas.annotations.Operation;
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
 * Xem buổi chạy, thống kê của người khác: chỉ bạn bè (hoặc chính mình). Không phải bạn bè: 7016 — app hiện
 * "Kết bạn để xem hoạt động". Dùng lại đúng các truy vấn của chính chủ (RunQueryService) với userId của chủ buổi chạy.
 */
@RestController
@RequestMapping(ApiConstants.API_BASE + "/runs/users/{userId}")
@RequiredArgsConstructor
@Tag(name = "Hoạt động của bạn bè", description = "Lịch sử, thống kê, chi tiết buổi chạy của bạn bè. Không phải bạn bè: 7016.")
public class FriendRunController {

    private final RunQueryService queryService;
    private final SocialClient socialClient;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Lịch sử chạy của bạn bè", description = "Như GET /runs (from, to, page, size, withTrack).")
    public ApiResponse<PageResponse<RunSummaryResponse>> history(@PathVariable @ValidId String userId,
                                                                 @Valid @ParameterObject RunHistoryQuery query) {
        requireCanView(userId);
        return ApiResponse.success(queryService.list(userId, query), translator.get("running.history.success"));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê của bạn bè", description = "Như GET /runs/statistics.")
    public ApiResponse<RunStatisticsResponse> statistics(
            @PathVariable @ValidId String userId,
            @RequestParam(defaultValue = "WEEK") String period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        requireCanView(userId);
        return ApiResponse.success(queryService.statistics(userId, period, date), translator.get("running.statistics.success"));
    }

    @GetMapping("/{runId}")
    @Operation(summary = "Chi tiết buổi chạy của bạn bè", description = "Như GET /runs/{runId}.")
    public ApiResponse<RunDetailResponse> detail(@PathVariable @ValidId String userId, @PathVariable @ValidId String runId) {
        requireCanView(userId);
        return ApiResponse.success(queryService.detail(userId, runId), translator.get("running.detail.success"));
    }

    @GetMapping("/{runId}/heart-rate")
    @Operation(summary = "Nhịp tim buổi chạy của bạn bè", description = "Như GET /runs/{runId}/heart-rate.")
    public ApiResponse<HeartRateSeriesResponse> heartRate(@PathVariable @ValidId String userId,
                                                          @PathVariable @ValidId String runId) {
        requireCanView(userId);
        return ApiResponse.success(queryService.heartRateSeries(userId, runId), translator.get("running.heart_rate.success"));
    }

    private void requireCanView(String ownerId) {
        String me = SecurityUtils.getCurrentUserId();
        if (!me.equals(ownerId) && !socialClient.areFriends(me, ownerId)) {
            throw new AppException(RunningErrorCode.NOT_FRIEND);
        }
    }
}
