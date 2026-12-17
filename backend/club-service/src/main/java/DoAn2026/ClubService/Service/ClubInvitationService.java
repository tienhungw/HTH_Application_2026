package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.InviteMemberRequest;
import DoAn2026.ClubService.Dto.Response.ClubMemberResponse;
import DoAn2026.ClubService.Dto.Response.InvitationResponse;
import DoAn2026.ClubService.Enums.InvitationStatus;
import DoAn2026.Common.Dto.PageResponse;


/**
 * Thành viên mời bạn bè vào CLB; người được mời đồng ý là vào luôn.
 */
public interface ClubInvitationService {

    InvitationResponse invite(String clubId, InviteMemberRequest request);

    // Mặc định PENDING; lời mời quá hạn mà job chưa quét hiển thị EXPIRED
    PageResponse<InvitationResponse> getReceived(InvitationStatus status, int page, int size);

    PageResponse<InvitationResponse> getClubInvitations(String clubId, InvitationStatus status, int page, int size);

    ClubMemberResponse accept(Long invitationId);

    InvitationResponse decline(Long invitationId);

    // Người mời, hoặc Collaborator trở lên của CLB
    InvitationResponse revoke(String clubId, Long invitationId);
}
