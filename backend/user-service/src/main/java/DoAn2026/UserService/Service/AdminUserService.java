package DoAn2026.UserService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.UserService.Dto.Response.AdminUserDetailResponse;
import DoAn2026.UserService.Dto.Response.AdminUserSummaryResponse;
import DoAn2026.UserService.Dto.Response.UserStatisticsResponse;


/**
 * Tra cứu cho admin. Không bao giờ trả thông tin sức khỏe hay chi tiết liên hệ khẩn cấp.
 */
public interface AdminUserService {

    PageResponse<AdminUserSummaryResponse> searchUsers(String keyword, AccountStatus status, Boolean onboardingCompleted,
                                                       int page, int size, String sortBy, String direction);

    AdminUserDetailResponse getUserDetail(String userId);

    UserStatisticsResponse getStatistics();
}
