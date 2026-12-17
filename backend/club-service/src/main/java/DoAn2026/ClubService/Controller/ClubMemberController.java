package DoAn2026.ClubService.Controller;

import DoAn2026.ClubService.Dto.Request.ApprovalRequest;
import DoAn2026.ClubService.Dto.Request.ChangeRoleRequest;
import DoAn2026.ClubService.Dto.Request.JoinClubRequest;
import DoAn2026.ClubService.Dto.Request.TransferLeadershipRequest;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.JoinClubResponse;
import DoAn2026.ClubService.Dto.Response.JoinRequestResponse;
import DoAn2026.ClubService.Enums.ApprovalAction;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.ClubService.Service.ClubMemberService;
import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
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


/**
 * Thành viên CLB (cùng ClubMemberService): tham gia, rời, quản lý thành viên và vai trò, yêu cầu tham gia CLB riêng tư.
 * Swagger vẫn chia hai nhóm: @Tag đặt ở từng method (springdoc cộng dồn @Tag của lớp và method).
 */
@RestController
@RequestMapping(ApiConstants.API_BASE + "/clubs/{clubId}")
@RequiredArgsConstructor
public class ClubMemberController {

    private static final String MEMBER_TAG = "Club Member";
    private static final String MEMBER_TAG_DESCRIPTION = "Tham gia, rời câu lạc bộ; quản lý thành viên và vai trò.";
    private static final String JOIN_REQUEST_TAG = "Club Join Request";
    private static final String JOIN_REQUEST_TAG_DESCRIPTION = "Yêu cầu tham gia câu lạc bộ riêng tư.";

    private final ClubMemberService clubMemberService;
    private final MessageTranslator translator;

    // ---------- Thành viên ----------

    @PostMapping("/join")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Tham gia CLB",
            description = "Công khai: vào ngay. Riêng tư: gửi yêu cầu chờ duyệt. Đang có lời mời: chấp nhận lời mời luôn.")
    public ApiResponse<JoinClubResponse> join(@PathVariable @ValidId String clubId,
                                              @Valid @RequestBody(required = false) JoinClubRequest request) {
        return ApiResponse.success(clubMemberService.join(clubId, request), translator.get("club.joined.success"));
    }

    @PostMapping("/leave")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Rời CLB", description = "Leader phải chuyển quyền trước khi rời.")
    public ApiResponse<Void> leave(@PathVariable @ValidId String clubId) {
        clubMemberService.leave(clubId);
        return ApiResponse.success(null, translator.get("club.left.success"));
    }

    @GetMapping("/members")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Danh sách thành viên (Member)", description = "Vai trò cao trước rồi vào sớm trước; keyword tìm theo tên.")
    public ApiResponse<PageResponse<ClubMemberResponse>> members(
            @PathVariable @ValidId String clubId,
            @RequestParam(required = false) ClubRole role,
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubMemberService.getMembers(clubId, role, keyword, page, size),
                translator.get("club.member.list.success"));
    }

    @DeleteMapping("/members/{userId}")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Xóa thành viên (Collaborator)",
            description = "Chỉ xóa được người có vai trò thấp hơn mình: Collaborator xóa Member, Leader xóa Collaborator và Member.")
    public ApiResponse<Void> remove(@PathVariable @ValidId String clubId, @PathVariable @ValidId String userId) {
        clubMemberService.removeMember(clubId, userId);
        return ApiResponse.success(null, translator.get("club.member.removed.success"));
    }

    @PatchMapping("/members/{userId}/role")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Đổi vai trò (Leader)", description = "Chỉ COLLABORATOR hoặc MEMBER; chuyển Leader dùng /transfer-leadership.")
    public ApiResponse<ClubMemberResponse> changeRole(@PathVariable @ValidId String clubId, @PathVariable @ValidId String userId,
                                                      @Valid @RequestBody ChangeRoleRequest request) {
        return ApiResponse.success(clubMemberService.changeRole(clubId, userId, request),
                translator.get("club.member.role_changed.success"));
    }

    @PostMapping("/transfer-leadership")
    @Tag(name = MEMBER_TAG, description = MEMBER_TAG_DESCRIPTION)
    @Operation(summary = "Chuyển quyền Leader (Leader)", description = "Người nhận phải là thành viên; Leader cũ thành Collaborator.")
    public ApiResponse<ClubDetailResponse> transferLeadership(@PathVariable @ValidId String clubId,
                                                              @Valid @RequestBody TransferLeadershipRequest request) {
        return ApiResponse.success(clubMemberService.transferLeadership(clubId, request),
                translator.get("club.leadership_transferred.success"));
    }

    // ---------- Yêu cầu tham gia ----------

    @GetMapping("/join-requests")
    @Tag(name = JOIN_REQUEST_TAG, description = JOIN_REQUEST_TAG_DESCRIPTION)
    @Operation(summary = "Danh sách yêu cầu tham gia (Collaborator)", description = "Mặc định PENDING, chờ lâu nhất trước.")
    public ApiResponse<PageResponse<JoinRequestResponse>> joinRequests(
            @PathVariable @ValidId String clubId,
            @RequestParam(required = false) JoinRequestStatus status,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(clubMemberService.getJoinRequests(clubId, status, page, size),
                translator.get("club.join_request.list.success"));
    }

    @PatchMapping("/join-requests/{requestId}")
    @Tag(name = JOIN_REQUEST_TAG, description = JOIN_REQUEST_TAG_DESCRIPTION)
    @Operation(summary = "Duyệt / từ chối yêu cầu tham gia",
            description = "Leader hoặc Collaborator. action = APPROVE: người gửi thành thành viên; REJECT: từ chối "
                    + "(không cần lý do, reason nếu gửi sẽ bị bỏ qua như trước). Thay POST .../approve và .../reject.")
    public ApiResponse<JoinRequestResponse> reviewJoinRequest(@PathVariable @ValidId String clubId, @PathVariable @Positive(message = "{validation.id.positive}") Long requestId,
                                                              @Valid @RequestBody ApprovalRequest request) {
        if (request.getAction() == ApprovalAction.APPROVE) {
            return ApiResponse.success(clubMemberService.approveJoinRequest(clubId, requestId),
                    translator.get("club.join_request.approved.success"));
        }
        return ApiResponse.success(clubMemberService.rejectJoinRequest(clubId, requestId),
                translator.get("club.join_request.rejected.success"));
    }

    @DeleteMapping("/join-requests/me")
    @Tag(name = JOIN_REQUEST_TAG, description = JOIN_REQUEST_TAG_DESCRIPTION)
    @Operation(summary = "Hủy yêu cầu tham gia của tôi")
    public ApiResponse<JoinRequestResponse> cancelMyJoinRequest(@PathVariable @ValidId String clubId) {
        return ApiResponse.success(clubMemberService.cancelMyJoinRequest(clubId),
                translator.get("club.join_request.cancelled.success"));
    }
}
