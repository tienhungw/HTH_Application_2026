package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.AlertOutcome;

import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một lần cảnh báo nhịp tim")
public class HeartRateAlertSummary {

    @Schema(format = "uuid")
    private String alertId;

    private int attempt;

    private int heartRate;

    private LocalDateTime startedAt;

    @Schema(description = "Null nếu đang mở")
    private AlertOutcome outcome;
}
