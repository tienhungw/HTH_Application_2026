package DoAn2026.UserService.Dto.Response;

import DoAn2026.UserService.Enums.Gender;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Chỉ số cơ thể cho service nội bộ (tính calo, gợi ý cường độ, lộ trình). Chỉ có mã bệnh lý,
 * không có ghi chú bệnh tự do, để hạn chế lộ dữ liệu nhạy cảm sang service khác.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BodyMetricsResponse {

    @Schema(format = "uuid")
    private String userId;
    private Gender gender;
    private BigDecimal heightCm;
    private BigDecimal weightKg;
    private LocalDate dateOfBirth;
    private Integer age;
    private List<String> conditionCodes;
    // Ngưỡng cảnh báo nhịp tim tự đặt (bpm); null = Running tự tính
    private Integer hrAlertThreshold;
}
