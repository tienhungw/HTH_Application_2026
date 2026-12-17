package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.UpdateReportStatusRequest;
import DoAn2026.SocialService.Dto.Response.AdminReportResponse;
import DoAn2026.SocialService.Dto.Response.ReportStatisticsResponse;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Enums.ReportType;
import DoAn2026.SocialService.Service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/reports")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Report", description = "Admin xem, xử lý và thống kê phản hồi/báo cáo.")
public class AdminReportController {

    private final ReportService reportService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách phản hồi / báo cáo",
            description = "Không lọc trạng thái: PENDING và IN_PROGRESS lên trước, chờ lâu nhất trước. "
                    + "Lọc trạng thái: mới nhất trước. keyword tìm trong tiêu đề.")
    public ApiResponse<PageResponse<AdminReportResponse>> list(
            @RequestParam(required = false) ReportType type,
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(reportService.getReports(type, status, keyword, page, size),
                translator.get("social.report.list.success"));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê", description = "Theo trạng thái, theo loại và 12 tháng gần nhất (giờ Việt Nam).")
    public ApiResponse<ReportStatisticsResponse> statistics() {
        return ApiResponse.success(reportService.getStatistics(), translator.get("social.report.statistics.success"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết phản hồi / báo cáo", description = "Kèm bản chụp đối tượng bị báo cáo lúc gửi.")
    public ApiResponse<AdminReportResponse> detail(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(reportService.getReport(id), translator.get("social.report.detail.success"));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Đổi trạng thái",
            description = "PENDING -> IN_PROGRESS/RESOLVED/REJECTED; IN_PROGRESS -> RESOLVED/REJECTED. RESOLVED, REJECTED "
                    + "bắt buộc ghi chú. Người gửi nhận thông báo.")
    public ApiResponse<AdminReportResponse> changeStatus(@PathVariable @Positive(message = "{validation.id.positive}") Long id,
                                                         @Valid @RequestBody UpdateReportStatusRequest request) {
        return ApiResponse.success(reportService.changeStatus(id, request),
                translator.get("social.report.status_updated.success"));
    }
}
