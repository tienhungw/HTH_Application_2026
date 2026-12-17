package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.ClubStatusRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubEventResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubSummaryResponse;
import DoAn2026.ClubService.Enums.ClubEventPhase;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubEventType;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubStatusAction;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Service.ClubEventQueryService;
import DoAn2026.ClubService.Service.ClubEventService;
import DoAn2026.ClubService.Service.ClubService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.ReasonRequest;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Utils.ReasonRules;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai.
 * Các đoạn cố định (requests, events, statistics) được Spring ưu tiên hơn {clubId}.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/clubs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin - Club", description = "Admin quản lý câu lạc bộ: xem, tạm khóa, mở khóa, xóa, thống kê; xem và hủy sự kiện của mọi CLB.")
public class AdminClubController {

    private final ClubService clubService;
    private final ClubEventService eventService;
    private final ClubEventQueryService eventQueryService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách CLB", description = "Mặc định mọi trạng thái trừ DELETED; status=DELETED mới thấy CLB đã xóa.")
    public ApiResponse<PageResponse<AdminClubSummaryResponse>> list(
            @RequestParam(required = false) ClubStatus status,
            @RequestParam(required = false) ClubVisibility visibility,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(required = false) @Min(value = 0, message = "{validation.min}") Integer minMembers,
            @RequestParam(required = false) @Min(value = 0, message = "{validation.min}") Integer maxMembers,
            @Parameter(description = "foundedAt (mặc định), memberCount, name, publishedEventCount")
            @RequestParam(defaultValue = "foundedAt")
            @Pattern(regexp = "foundedAt|memberCount|name|publishedEventCount", message = "{validation.pattern}") String sortBy,
            @RequestParam(defaultValue = "desc") @Pattern(regexp = "(?i)asc|desc", message = "{validation.pattern}") String direction,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubService.searchForAdmin(status, visibility, keyword, minMembers, maxMembers, sortBy,
                direction, page, size), translator.get("club.list.success"));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê câu lạc bộ toàn hệ thống",
            description = "Theo trạng thái, hình thức, 12 tháng gần nhất, yêu cầu, sự kiện; top 5 CLB đông người / nhiều sự kiện.")
    public ApiResponse<AdminClubStatisticsResponse> statistics() {
        return ApiResponse.success(clubService.getAdminStatistics(), translator.get("club.statistics.success"));
    }

    @GetMapping("/{clubId}")
    @Operation(summary = "Chi tiết CLB", description = "Thấy cả CLB đã xóa; kèm số yêu cầu tham gia và sự kiện đang chờ duyệt.")
    public ApiResponse<AdminClubDetailResponse> detail(@PathVariable @ValidId String clubId) {
        return ApiResponse.success(clubService.getForAdmin(clubId), translator.get("club.detail.success"));
    }

    @PatchMapping("/{clubId}/status")
    @Operation(summary = "Tạm khóa / mở khóa CLB",
            description = "action = SUSPEND: chỉ từ ACTIVE, bắt buộc lý do 5-500 ký tự; thành viên nhận thông báo kèm lý do, "
                    + "mọi thao tác trong CLB bị chặn (CLUB_SUSPENDED). action = REACTIVATE: chỉ từ SUSPENDED, lý do tùy chọn; "
                    + "thành viên nhận thông báo. Thay PATCH .../suspend và .../reactivate.")
    public ApiResponse<AdminClubDetailResponse> changeStatus(@PathVariable @ValidId String clubId,
                                                             @Valid @RequestBody ClubStatusRequest request) {
        if (request.getAction() == ClubStatusAction.SUSPEND) {
            return ApiResponse.success(clubService.suspend(clubId, ReasonRules.require(request.getReason())),
                    translator.get("club.suspended.success"));
        }
        return ApiResponse.success(clubService.reactivate(clubId), translator.get("club.reactivated.success"));
    }

    @DeleteMapping("/{clubId}")
    @Operation(summary = "Xóa CLB",
            description = "Cùng logic xóa của Leader (hủy yêu cầu, lời mời, sự kiện đang mở). Mọi thành viên kể cả Leader "
                    + "nhận thông báo kèm lý do.")
    public ApiResponse<Void> delete(@PathVariable @ValidId String clubId, @Valid @RequestBody ReasonRequest request) {
        clubService.deleteByAdmin(clubId, request.getReason());
        return ApiResponse.success(null, translator.get("club.deleted.success"));
    }

    // ---------- Sự kiện của mọi CLB (trước đây AdminClubEventController, đường dẫn giữ nguyên) ----------

    @GetMapping("/events")
    @Operation(summary = "Danh sách sự kiện của mọi CLB", description = "Mọi CLB, mới tạo trước; lọc trạng thái, loại, giai đoạn, CLB, tên.")
    public ApiResponse<PageResponse<AdminClubEventResponse>> list(
            @RequestParam(required = false) ClubEventStatus status,
            @RequestParam(required = false) ClubEventType type,
            @RequestParam(required = false) ClubEventPhase phase,
            @RequestParam(required = false) @ValidId String clubId,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(eventQueryService.searchForAdmin(status, type, phase, clubId, keyword, page, size),
                translator.get("club.event.list.success"));
    }

    @PostMapping("/events/{eventId}/cancel")
    @Operation(summary = "Hủy sự kiện của một CLB",
            description = "Sự kiện chờ duyệt hoặc đã đăng chưa kết thúc. Người tham gia và Leader nhận thông báo kèm lý do.")
    public ApiResponse<AdminClubEventResponse> cancel(@PathVariable @ValidId String eventId, @Valid @RequestBody ReasonRequest request) {
        return ApiResponse.success(eventService.cancelByAdmin(eventId, request.getReason()),
                translator.get("club.event.cancelled.success"));
    }
}
