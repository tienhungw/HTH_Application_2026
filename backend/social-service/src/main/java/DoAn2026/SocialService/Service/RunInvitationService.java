package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.SocialService.Dto.Request.CreateRunInvitationRequest;
import DoAn2026.SocialService.Dto.Response.RunInvitationResponse;
import DoAn2026.SocialService.Enums.RunInvitationStatus;


public interface RunInvitationService {

    RunInvitationResponse createInvitation(CreateRunInvitationRequest request);

    PageResponse<RunInvitationResponse> getReceived(RunInvitationStatus status, int page, int size);

    PageResponse<RunInvitationResponse> getSent(RunInvitationStatus status, int page, int size);

    RunInvitationResponse accept(Long invitationId);

    RunInvitationResponse decline(Long invitationId);

    RunInvitationResponse cancel(Long invitationId);
}
