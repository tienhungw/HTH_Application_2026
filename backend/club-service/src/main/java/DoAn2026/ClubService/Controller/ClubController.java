package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.DeleteClubRequest;
import DoAn2026.ClubService.Dto.Request.UpdateClubRequest;
import DoAn2026.ClubService.Dto.Request.UploadSignatureRequest;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.ClubSuggestionResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.UserClubStatsResponse;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.ClubService.Service.ClubContentService;
import DoAn2026.ClubService.Service.ClubEventService;
import DoAn2026.ClubService.Service.ClubInsightService;
import DoAn2026.ClubService.Service.ClubRequestService;
import DoAn2026.ClubService.Service.ClubService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Utils.MessageTranslator;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs")
@RequiredArgsConstructor
@Tag(name = "Club", description = "Tìm kiếm, xem, sửa, xóa câu lạc bộ. Vai trò trong CLB kiểm tra ở mỗi request.")
public class ClubController {

    private final ClubService clubService;
    private final ClubContentService contentService;
    private final ClubEventService eventService;
    private final ClubRequestService clubRequestService;
    private final ClubInsightService insightService;
    private final MessageTranslator translator;

    @GetMapping("/search")
    @Operation(summary = "Tìm câu lạc bộ",
            description = "Chỉ CLB đang hoạt động, cả công khai lẫn riêng tư. keyword tìm theo tên và mã CLB.")
    public ApiResponse<PageResponse<ClubSummaryResponse>> search(
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(required = false) ClubVisibility visibility,
            @Parameter(description = "true: chỉ CLB mình đã tham gia; false: chỉ CLB chưa tham gia; bỏ trống: tất cả")
            @RequestParam(required = false) Boolean joined,
            @RequestParam(required = false) @Min(value = 0, message = "{validation.min}") Integer minMembers,
            @RequestParam(required = false) @Min(value = 0, message = "{validation.min}") Integer maxMembers,
            @Parameter(description = "memberCount (mặc định), foundedAt, name, publishedEventCount")
            @RequestParam(defaultValue = "memberCount")
            @Pattern(regexp = "memberCount|foundedAt|name|publishedEventCount", message = "{validation.pattern}") String sortBy,
            @RequestParam(defaultValue = "desc")
            @Pattern(regexp = "(?i)asc|desc", message = "{validation.pattern}") String direction,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubService.search(keyword, visibility, joined, minMembers, maxMembers, sortBy, direction,
                page, size), translator.get("club.search.success"));
    }

    @GetMapping("/me")
    @Operation(summary = "CLB của tôi", description = "Đang hoạt động hoặc tạm khóa; vai trò cao trước rồi theo tên.")
    public ApiResponse<PageResponse<ClubSummaryResponse>> mine(
            @RequestParam(required = false) ClubRole role,
            @Parameter(description = "Tìm trong tên / mã CLB (lọc ở database, phân trang đúng)")
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubService.getMyClubs(role, keyword, page, size), translator.get("club.list.success"));
    }

    @GetMapping("/{clubId}")
    @Operation(summary = "Chi tiết câu lạc bộ",
            description = "Thông tin công khai, người ngoài cũng xem được. CLB tạm khóa chỉ thành viên xem được.")
    public ApiResponse<ClubDetailResponse> detail(@PathVariable @ValidId String clubId) {
        return ApiResponse.success(clubService.getClub(clubId), translator.get("club.detail.success"));
    }

    @GetMapping("/users/{userId}/stats")
    @Operation(summary = "Số CLB của một người", description = "Dùng ở trang xem thông tin bạn bè; chỉ đếm CLB đang hoạt động.")
    public ApiResponse<UserClubStatsResponse> userStats(@PathVariable @ValidId String userId) {
        return ApiResponse.success(clubService.getUserStats(userId), translator.get("club.user_stats.success"));
    }

    @PatchMapping("/{clubId}")
    @Operation(summary = "Sửa thông tin CLB (Leader)",
            description = "Trường null = không đổi. Đổi sang công khai thì mọi yêu cầu tham gia đang chờ được duyệt (nếu còn chỗ).")
    public ApiResponse<ClubDetailResponse> update(@PathVariable @ValidId String clubId, @Valid @RequestBody UpdateClubRequest request) {
        return ApiResponse.success(clubService.update(clubId, request), translator.get("club.updated.success"));
    }

    @DeleteMapping("/{clubId}")
    @Operation(summary = "Xóa CLB (Leader)",
            description = "Nhập lại đúng tên CLB để xác nhận. Không hoàn tác được; thành viên nhận thông báo.")
    public ApiResponse<Void> delete(@PathVariable @ValidId String clubId, @Valid @RequestBody DeleteClubRequest request) {
        clubService.delete(clubId, request);
        return ApiResponse.success(null, translator.get("club.deleted.success"));
    }

    // ---------- Thống kê CLB và gợi ý CLB (trước đây ClubInsightController, đường dẫn giữ nguyên) ----------

    @GetMapping("/{clubId}/statistics")
    @Operation(summary = "Thống kê CLB (Member)",
            description = "Vai trò, thành viên mới 6 tháng, sự kiện, tỉ lệ thành viên tham gia sự kiện, top 5 người chạy 30 ngày.")
    public ApiResponse<ClubStatisticsResponse> statistics(@PathVariable @ValidId String clubId) {
        return ApiResponse.success(insightService.getStatistics(clubId), translator.get("club.statistics.success"));
    }

    @GetMapping("/suggestions")
    @Operation(summary = "Gợi ý CLB",
            description = "Ưu tiên CLB có bạn bè là thành viên (FRIENDS), rồi CLB hoạt động nhiều 30 ngày qua (ACTIVE); "
                    + "chưa đủ thì bổ sung CLB công khai đông người (POPULAR). Không gợi ý CLB đã tham gia hoặc đang chờ duyệt.")
    public ApiResponse<List<ClubSuggestionResponse>> suggestions(
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "{validation.min}")
            @Max(value = 20, message = "{validation.max}") int limit) {
        return ApiResponse.success(insightService.suggest(limit), translator.get("club.suggestion.success"));
    }

    @PostMapping("/uploads/signature")
    @Operation(summary = "Chữ ký upload ảnh",
            description = "purpose = CLUB_REQUEST_AVATAR: ảnh đại diện cho yêu cầu tạo CLB, thư mục doan2026/club-requests/{userId}. "
                    + "CLUB_AVATAR (Leader): doan2026/clubs/{clubId}. EVENT_COVER (Collaborator): doan2026/clubs/{clubId}/events. "
                    + "POST_IMAGE (Collaborator): doan2026/clubs/{clubId}/posts. Chỉ jpg, jpeg, png, webp. clubId bắt buộc trừ "
                    + "CLUB_REQUEST_AVATAR. Thay 4 API .../signature cũ.")
    public ApiResponse<UploadSignatureResponse> uploadSignature(@Valid @RequestBody UploadSignatureRequest request) {
        UploadSignatureResponse signature = switch (request.getPurpose()) {
            case CLUB_REQUEST_AVATAR -> clubRequestService.createAvatarSignature();
            case CLUB_AVATAR -> clubService.createAvatarSignature(requireClubId(request));
            case EVENT_COVER -> eventService.createCoverSignature(requireClubId(request));
            case POST_IMAGE -> contentService.createImageSignature(requireClubId(request));
        };
        return ApiResponse.success(signature, translator.get("club.avatar_signature.success"));
    }

    // Quyền theo CLB (Leader / Collaborator) kiểm tra trong từng service như trước
    private static String requireClubId(UploadSignatureRequest request) {
        if (request.getClubId() == null) {
            throw new FieldValidationException("clubId", "validation.not_null");
        }
        return request.getClubId();
    }
}
