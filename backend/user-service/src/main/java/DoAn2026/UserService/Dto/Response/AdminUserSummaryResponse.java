package DoAn2026.UserService.Dto.Response;

import DoAn2026.Common.Enums.AccountStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một dòng trong danh sách người dùng của admin")
public class AdminUserSummaryResponse {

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
}
