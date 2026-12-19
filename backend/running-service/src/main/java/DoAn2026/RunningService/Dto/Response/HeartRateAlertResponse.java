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
@Schema(description = "Kết quả bấm Tắt cảnh báo")
public class HeartRateAlertResponse {

    @Schema(format = "uuid")
    private String alertId;

    private AlertOutcome outcome;

    @Schema(description = "Không cảnh báo nữa tới thời điểm này")
    private LocalDateTime mutedUntil;
}
