package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.ChangeRoleRequest;
import DoAn2026.ClubService.Dto.Request.JoinClubRequest;
import DoAn2026.ClubService.Dto.Request.TransferLeadershipRequest;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.JoinClubResponse;
import DoAn2026.ClubService.Dto.Response.JoinRequestResponse;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.JoinRequestStatus;
import DoAn2026.Common.Dto.PageResponse;


/**
 * Tham gia, rời CLB và quản lý thành viên, vai trò.
 */
public interface ClubMemberService {

    // Công khai: vào ngay; riêng tư: tạo yêu cầu chờ duyệt; có lời mời đang chờ: chấp nhận luôn
    JoinClubResponse join(String clubId, JoinClubRequest request);

    void leave(String clubId);

    PageResponse<ClubMemberResponse> getMembers(String clubId, ClubRole role, String keyword, int page, int size);

    void removeMember(String clubId, String userId);

    ClubMemberResponse changeRole(String clubId, String userId, ChangeRoleRequest request);

    ClubDetailResponse transferLeadership(String clubId, TransferLeadershipRequest request);

    // ---------- Yêu cầu tham gia CLB riêng tư ----------
    // Mặc định PENDING, chờ lâu nhất trước
    PageResponse<JoinRequestResponse> getJoinRequests(String clubId, JoinRequestStatus status, int page, int size);

    JoinRequestResponse approveJoinRequest(String clubId, Long requestId);

    JoinRequestResponse rejectJoinRequest(String clubId, Long requestId);

    JoinRequestResponse cancelMyJoinRequest(String clubId);
}
