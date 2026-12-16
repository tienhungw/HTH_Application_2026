package DoAn2026.UserService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê người dùng cho trang quản trị")
public class UserStatisticsResponse {

    @Schema(description = "Tổng hồ sơ, không tính tài khoản đã xóa")
    private long totalUsers;
    private long activeUsers;
    private long lockedUsers;
    private long pendingUsers;
    private long onboardingCompletedUsers;

    @Schema(description = "Tỷ lệ hoàn thành onboarding (%)", example = "75.50")
    private BigDecimal onboardingCompletionRate;

    @Schema(description = "12 tháng gần nhất, tháng không có người dùng mới có count = 0")
    private List<MonthlyCount> newUsersByMonth;

    @Schema(description = "Khóa MALE, FEMALE, OTHER, UNKNOWN")
    private Map<String, Long> genderDistribution;

    @Schema(description = "Khóa UNDER_18, 18_24, 25_34, 35_44, 45_54, 55_PLUS, UNKNOWN")
    private Map<String, Long> ageGroups;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MonthlyCount {

        @Schema(example = "2026-10")
        private String month;

        private long count;
    }
}
