package DoAn2026.UserService.Dto.Request;

import DoAn2026.UserService.Enums.Gender;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin sức khỏe (gửi đầy đủ, thay thế toàn bộ thông tin cũ)")
public class HealthProfileRequest {

    @Schema(description = "Giới tính: MALE, FEMALE, OTHER", example = "MALE")
    @NotNull(message = "{validation.not_null}")
    private Gender gender;

    @Schema(description = "Chiều cao (cm), 80.0 - 250.0", example = "170.5")
    @NotNull(message = "{validation.not_null}")
    @DecimalMin(value = "80.0", message = "{validation.decimal.min}")
    @DecimalMax(value = "250.0", message = "{validation.decimal.max}")
    @Digits(integer = 3, fraction = 1, message = "{validation.digits}")
    private BigDecimal heightCm;

    @Schema(description = "Cân nặng (kg), 20.0 - 300.0", example = "65.0")
    @NotNull(message = "{validation.not_null}")
    @DecimalMin(value = "20.0", message = "{validation.decimal.min}")
    @DecimalMax(value = "300.0", message = "{validation.decimal.max}")
    @Digits(integer = 3, fraction = 1, message = "{validation.digits}")
    private BigDecimal weightKg;

    @Schema(description = "Có bệnh lý hay không. false thì conditionCodes phải rỗng và không có otherConditionNote", example = "true")
    @NotNull(message = "{validation.not_null}")
    private Boolean hasMedicalCondition;

    @Schema(description = "Mã bệnh lý trong danh mục (GET /users/medical-conditions)", example = "[\"ASTHMA\"]")
    @Size(max = 10, message = "{validation.size.max}")
    @Builder.Default
    private List<@Pattern(regexp = "^[A-Z_]{2,30}$", message = "{user.validation.condition_code.invalid}") String> conditionCodes
            = new ArrayList<>();

    @Schema(description = "Bệnh khác không có trong danh mục", example = "Thoát vị đĩa đệm")
    @Size(max = 255, message = "{validation.size.max}")
    private String otherConditionNote;

    @Schema(description = "Ngưỡng cảnh báo nhịp tim tự đặt (bpm, 100 - 220). Bỏ trống / null: hệ thống tự tính theo "
            + "tuổi và bệnh tim (Running Service)", example = "165")
    @Min(value = 100, message = "{validation.min}")
    @Max(value = 220, message = "{validation.max}")
    private Integer hrAlertThreshold;
}
