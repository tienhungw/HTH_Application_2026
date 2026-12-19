package DoAn2026.RunningService.Controller;

import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.RunningService.Dto.Request.IntegrityReviewRequest;
import DoAn2026.RunningService.Dto.Response.AdminFlaggedRunResponse;
import DoAn2026.RunningService.Dto.Response.AdminRunStatisticsResponse;
import DoAn2026.RunningService.Dto.Response.RunIntegrityTrackResponse;
import DoAn2026.RunningService.Enums.IntegrityReason;
import DoAn2026.RunningService.Service.RunIntegrityService;
import DoAn2026.RunningService.Service.RunQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@Validated
@RequestMapping("/api/v1/admin/runs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin buổi chạy", description = "Chỉ admin")
public class AdminRunController {

    private final RunQueryService queryService;
    private final RunIntegrityService integrityService;
    private final MessageTranslator translator;

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê toàn hệ thống",
            description = "Số buổi, quãng đường, buổi đang chạy, lý do kết thúc, số buổi 30 ngày qua theo ngày, cảnh báo "
                    + "nhịp tim và SOS 30 ngày qua, điểm đánh giá trung bình và phân bố 1–5 sao.")
    public ApiResponse<AdminRunStatisticsResponse> statistics() {
        return ApiResponse.success(queryService.adminStatistics(), translator.get("running.admin.statistics.success"));
    }

    @GetMapping("/flagged")
    @Operation(summary = "Buổi chạy bị gắn cờ nghi gian lận",
            description = "Mới nhất trước. status mặc định SUSPECTED (CLEARED, CONFIRMED_CHEAT để xem đã xử lý); "
                    + "from/to lọc theo thời điểm bắt đầu; reason lọc theo mã lý do.")
    public ApiResponse<PageResponse<AdminFlaggedRunResponse>> flagged(
            @RequestParam(required = false) RunIntegrityStatus status,
            @RequestParam(required = false) LocalDateTime from,
            @RequestParam(required = false) LocalDateTime to,
            @RequestParam(required = false) IntegrityReason reason,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size) {
        return ApiResponse.success(integrityService.searchFlagged(status, from, to, reason, page, size),
                translator.get("running.admin.flagged.success"));
    }

    @GetMapping("/{runId}")
    @Operation(summary = "Chi tiết buổi chạy để xem xét",
            description = "Đường chạy (GeoJSON), các khoảng nghi ngờ (thời gian, tốc độ, nhịp tim, quãng đường) và các lần "
                    + "IMPOSSIBLE_TRAVEL của thiết bị quanh thời gian buổi chạy.")
    public ApiResponse<RunIntegrityTrackResponse> detail(@PathVariable @ValidId String runId) {
        return ApiResponse.success(integrityService.adminDetail(runId), translator.get("running.admin.run_detail.success"));
    }

    @PatchMapping("/{runId}/integrity")
    @Operation(summary = "Kết luận buổi chạy bị gắn cờ",
            description = "CLEARED: bỏ cờ ở mọi nơi. CONFIRMED_CHEAT: loại khỏi mọi bảng xếp hạng CLB, trừ khỏi tổng "
                    + "quãng đường, không tính thống kê cá nhân. Người chạy nhận thông báo kết quả. Chỉ buổi đã kết thúc "
                    + "và từng bị gắn cờ (7015).")
    public ApiResponse<RunIntegrityTrackResponse> review(@PathVariable @ValidId String runId,
                                                         @Valid @RequestBody IntegrityReviewRequest request) {
        return ApiResponse.success(integrityService.review(runId, request),
                translator.get("running.admin.integrity_review.success"));
    }
}
