package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.CreateReportRequest;
import DoAn2026.SocialService.Dto.Response.ReportResponse;
import DoAn2026.SocialService.Enums.ReportStatus;
import DoAn2026.SocialService.Service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/reports")
@RequiredArgsConstructor
@Tag(name = "Report", description = "Phản hồi, khiếu nại và báo cáo người dùng / tin nhắn / CLB. Tối đa 10 lần mỗi ngày.")
public class ReportController {

    private final ReportService reportService;
    private final MessageTranslator translator;

    @PostMapping
    @Operation(summary = "Gửi phản hồi / báo cáo",
            description = "REPORT_MESSAGE chỉ với tin người khác gửi cho mình. Đối tượng được chụp lại lúc gửi để admin "
                    + "vẫn xem được khi tin bị thu hồi. Ảnh minh chứng upload trước bằng chữ ký.")
    public ResponseEntity<ApiResponse<ReportResponse>> create(@Valid @RequestBody CreateReportRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(reportService.create(request), translator.get("social.report.created.success")));
    }

    @GetMapping("/me")
    @Operation(summary = "Phản hồi / báo cáo của tôi", description = "Mới nhất trước, lọc theo trạng thái (tùy chọn).")
    public ApiResponse<PageResponse<ReportResponse>> mine(
            @RequestParam(required = false) ReportStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(reportService.getMyReports(status, page, size), translator.get("social.report.list.success"));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết phản hồi / báo cáo của tôi")
    public ApiResponse<ReportResponse> detail(@PathVariable @Positive(message = "{validation.id.positive}") Long id) {
        return ApiResponse.success(reportService.getMyReport(id), translator.get("social.report.detail.success"));
    }
}
