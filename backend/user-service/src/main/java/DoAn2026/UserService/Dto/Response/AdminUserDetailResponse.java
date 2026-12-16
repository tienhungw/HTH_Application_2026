package DoAn2026.UserService.Dto.Response;

import DoAn2026.Common.Enums.AccountStatus;
import DoAn2026.UserService.Enums.Language;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;

/**
 * Admin không xem được thông tin sức khỏe và chi tiết liên hệ khẩn cấp (dữ liệu nhạy cảm),
 * chỉ biết số lượng liên hệ.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Chi tiết người dùng cho admin (không gồm sức khỏe và liên hệ khẩn cấp)")
public class AdminUserDetailResponse {

    @Schema(format = "uuid")
    private String userId;
    private String displayName;
    private String email;
    private String phoneNumber;
    private String avatarUrl;
    private AccountStatus accountStatus;
    private boolean onboardingCompleted;
    private int totalRuns;
    private BigDecimal totalDistanceKm;
    private LocalDateTime createdAt;

    private LocalDate dateOfBirth;
    private Integer age;
    private String bio;
    private Language language;
    private LocalDateTime onboardingCompletedAt;
    private int emergencyContactCount;
}
