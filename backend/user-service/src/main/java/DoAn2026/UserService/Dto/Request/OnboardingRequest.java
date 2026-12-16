package DoAn2026.UserService.Dto.Request;

import DoAn2026.Common.Validator.ValidDateOfBirth;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin bắt buộc nhập lần đầu sau khi đăng ký")
public class OnboardingRequest {

    @Schema(description = "Ngày sinh (tuổi từ 10 đến 100)", example = "2000-05-20")
    @NotNull(message = "{validation.not_null}")
    @ValidDateOfBirth(minAge = 10, maxAge = 100)
    private LocalDate dateOfBirth;

    @Schema(description = "Giới thiệu bản thân (tùy chọn)", example = "Mê chạy bộ buổi sáng")
    @Size(max = 500, message = "{validation.size.max}")
    private String bio;

    @NotNull(message = "{validation.not_null}")
    @Valid
    private HealthProfileRequest health;

    @Schema(description = "1 đến 5 liên hệ khẩn cấp; không chọn mặc định thì liên hệ đầu tiên là mặc định")
    @NotNull(message = "{validation.not_null}")
    @Size(min = 1, max = 5, message = "{validation.size}")
    private List<@Valid @NotNull(message = "{validation.not_null}") EmergencyContactRequest> emergencyContacts;
}
