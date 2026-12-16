package DoAn2026.UserService.Dto.Response;

import DoAn2026.UserService.Enums.Gender;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin sức khỏe (chỉ chủ tài khoản xem được)")
public class HealthProfileResponse {

    private Gender gender;
    private BigDecimal heightCm;
    private BigDecimal weightKg;
    private boolean hasMedicalCondition;
    private List<MedicalConditionResponse> conditions;
    private String otherConditionNote;
    @Schema(description = "Ngưỡng cảnh báo nhịp tim tự đặt (bpm); null = hệ thống tự tính")
    private Integer hrAlertThreshold;
    private LocalDateTime updatedAt;
}
