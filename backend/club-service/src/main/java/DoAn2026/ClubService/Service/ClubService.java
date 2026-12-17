package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Dto.Request.DeleteClubRequest;
import DoAn2026.ClubService.Dto.Request.UpdateClubRequest;
import DoAn2026.ClubService.Dto.Response.AdminClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubStatisticsResponse;
import DoAn2026.ClubService.Dto.Response.AdminClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.ClubDetailResponse;
import DoAn2026.ClubService.Dto.Response.ClubSummaryResponse;
import DoAn2026.ClubService.Dto.Response.UserClubStatsResponse;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Enums.ClubVisibility;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;


/**
 * Tìm kiếm, xem, sửa, xóa CLB.
 */
public interface ClubService {

    PageResponse<ClubSummaryResponse> search(String keyword, ClubVisibility visibility, Boolean joined, Integer minMembers,
                                             Integer maxMembers, String sortBy, String direction, int page, int size);

    PageResponse<ClubSummaryResponse> getMyClubs(ClubRole role, String keyword, int page, int size);

    ClubDetailResponse getClub(String clubId);

    UserClubStatsResponse getUserStats(String userId);

    ClubDetailResponse update(String clubId, UpdateClubRequest request);

    UploadSignatureResponse createAvatarSignature(String clubId);

    void delete(String clubId, DeleteClubRequest request);

    // ---------- Admin hệ thống quản lý CLB: xem (cả CLB đã xóa), tạm khóa, mở khóa, xóa, thống kê ----------
    PageResponse<AdminClubSummaryResponse> searchForAdmin(ClubStatus status, ClubVisibility visibility, String keyword,
                                                    Integer minMembers, Integer maxMembers, String sortBy,
                                                    String direction, int page, int size);

    AdminClubDetailResponse getForAdmin(String clubId);

    AdminClubDetailResponse suspend(String clubId, String reason);

    AdminClubDetailResponse reactivate(String clubId);

    void deleteByAdmin(String clubId, String reason);

    AdminClubStatisticsResponse getAdminStatistics();
}
