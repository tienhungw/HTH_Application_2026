package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.CreateClubRequestRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubRequestResponse;
import DoAn2026.ClubService.Dto.Response.ClubRequestResponse;
import DoAn2026.ClubService.Enums.ClubRequestStatus;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;


/**
 * Người dùng xin lập CLB (admin duyệt ở AdminClubRequestService).
 */
public interface ClubRequestService {

    ClubRequestResponse create(CreateClubRequestRequest request);

    PageResponse<ClubRequestResponse> getMyRequests(ClubRequestStatus status, int page, int size);

    ClubRequestResponse cancel(String requestId);

    UploadSignatureResponse createAvatarSignature();

    // ---------- Admin duyệt hoặc từ chối yêu cầu tạo CLB ----------
    // Mặc định PENDING, chờ lâu nhất trước
    PageResponse<AdminClubRequestResponse> getRequests(ClubRequestStatus status, String keyword, int page, int size);

    AdminClubRequestResponse getRequest(String requestId);

    // Tạo CLB, người gửi thành Leader, member_count = 1
    AdminClubRequestResponse approve(String requestId);

    // reason đã kiểm tra (ReasonRules)
    AdminClubRequestResponse reject(String requestId, String reason);
}
