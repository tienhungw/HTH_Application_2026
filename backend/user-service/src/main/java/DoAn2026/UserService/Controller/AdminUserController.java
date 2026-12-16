package DoAn2026.UserService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.UserService.Dto.Response.AdminUserDetailResponse;
import DoAn2026.UserService.Dto.Response.AdminUserSummaryResponse;
import DoAn2026.UserService.Dto.Response.UserStatisticsResponse;
import DoAn2026.UserService.Service.AdminUserService;
import DoAn2026.Common.Utils.MessageTranslator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


/**
 * Gateway đã chặn /api/v1/admin/** với người không phải ADMIN; @PreAuthorize là lớp bảo vệ thứ hai.
 * Admin không xem được thông tin sức khỏe và chi tiết liên hệ khẩn cấp.
 */
@RestController
@RequestMapping(ApiConstants.ADMIN_BASE + "/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Quản trị người dùng", description = "Tra cứu và thống kê người dùng. Chỉ dành cho ADMIN.")
public class AdminUserController {

    private final AdminUserService adminUserService;
    private final MessageTranslator translator;

    @GetMapping
    @Operation(summary = "Danh sách người dùng", description = "Tìm theo tên, email, số điện thoại; lọc theo trạng thái và onboarding.")
    public ApiResponse<PageResponse<AdminUserSummaryResponse>> search(
            @Parameter(description = "Từ khóa trong tên, email, số điện thoại")
            @RequestParam(required = false) @Size(max = 100, message = "{validation.size.max}") String keyword,
            @RequestParam(required = false) AccountStatus status,
            @RequestParam(required = false) Boolean onboardingCompleted,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 100, message = "{validation.max}") int size,
            @Parameter(description = "createdAt, displayName hoặc totalDistanceM")
            @RequestParam(defaultValue = "createdAt")
            @Pattern(regexp = "createdAt|displayName|totalDistanceM", message = "{user.validation.sort_by.invalid}") String sortBy,
            @Parameter(description = "asc hoặc desc")
            @RequestParam(defaultValue = "desc")
            @Pattern(regexp = "(?i)asc|desc", message = "{user.validation.direction.invalid}") String direction) {
        return ApiResponse.success(
                adminUserService.searchUsers(keyword, status, onboardingCompleted, page, size, sortBy, direction),
                translator.get("user.admin.list.success"));
    }

    @GetMapping("/statistics")
    @Operation(summary = "Thống kê người dùng",
            description = "Số lượng theo trạng thái, tỷ lệ onboarding, người dùng mới 12 tháng gần nhất, phân bố giới tính và nhóm tuổi.")
    public ApiResponse<UserStatisticsResponse> statistics() {
        return ApiResponse.success(adminUserService.getStatistics(), translator.get("user.admin.statistics.success"));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Chi tiết người dùng", description = "Không gồm thông tin sức khỏe và chi tiết liên hệ khẩn cấp.")
    public ApiResponse<AdminUserDetailResponse> detail(@PathVariable @ValidId String userId) {
        return ApiResponse.success(adminUserService.getUserDetail(userId), translator.get("user.admin.detail.success"));
    }
}
