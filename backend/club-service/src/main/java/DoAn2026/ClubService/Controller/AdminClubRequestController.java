package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.ApprovalRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubRequestResponse;
import DoAn2026.ClubService.Enums.ApprovalAction;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.ClubService.Service.ClubRequestService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.ReasonRules;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
@RequestMapping(ApiConstants.ADMIN_BASE + "/clubs/requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Club Request", description = "Admin duyệt hoặc từ chối yêu cầu tạo câu lạc bộ.")
public class AdminClubRequestController {

    private final ClubRequestService clubRequestService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách yêu cầu tạo CLB", description = "Mặc định PENDING, chờ lâu nhất trước; keyword tìm theo tên.")
    public ApiResponse<PageResponse<AdminClubRequestResponse>> list(
            @RequestParam(required = false) ClubRequestStatus status,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubRequestService.getRequests(status, keyword, page, size),
                translator.get("club.request.list.success"));
    }

    @GetMapping("/{requestId}")
    @Operation(summary = "Chi tiết yêu cầu tạo CLB", description = "Kèm số CLB người gửi đang làm Leader.")
    public ApiResponse<AdminClubRequestResponse> detail(@PathVariable @ValidId String requestId) {
        return ApiResponse.success(clubRequestService.getRequest(requestId), translator.get("club.request.detail.success"));
    }

    @PatchMapping("/{requestId}")
    @Operation(summary = "Duyệt / từ chối yêu cầu tạo CLB",
            description = "action = APPROVE: tạo CLB, người gửi thành Leader. action = REJECT: bắt buộc lý do 5-500 ký tự, "
                    + "gửi cho người xin lập CLB. Thay POST .../approve và .../reject.")
    public ApiResponse<AdminClubRequestResponse> review(@PathVariable @ValidId String requestId,
                                                        @Valid @RequestBody ApprovalRequest request) {
        if (request.getAction() == ApprovalAction.APPROVE) {
            return ApiResponse.success(clubRequestService.approve(requestId), translator.get("club.request.approved.success"));
        }
        return ApiResponse.success(clubRequestService.reject(requestId, ReasonRules.require(request.getReason())),
                translator.get("club.request.rejected.success"));
    }
}
