package DoAn2026.UserService.Dto.Response;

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
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Hồ sơ đầy đủ của chính người dùng")
public class MyProfileResponse {

    @Schema(format = "uuid")
    private String userId;
    private String displayName;
    private String email;
    private String phoneNumber;
    private String avatarUrl;
    private LocalDate dateOfBirth;

    @Schema(description = "Tuổi tính theo giờ Việt Nam")
    private Integer age;

    private String bio;
    private Language language;

    @Schema(description = "false thì app hiển thị màn hình nhập thông tin lần đầu")
    private boolean onboardingCompleted;

    private LocalDateTime onboardingCompletedAt;
    private LocalDateTime joinedAt;
    private BigDecimal totalDistanceKm;
    private int totalRuns;

    @Schema(description = "null nếu chưa nhập")
    private HealthProfileResponse health;

    private List<EmergencyContactResponse> emergencyContacts;
}
