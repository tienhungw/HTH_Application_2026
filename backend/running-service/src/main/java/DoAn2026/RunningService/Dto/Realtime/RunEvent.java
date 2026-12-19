package DoAn2026.RunningService.Dto.Realtime;

import DoAn2026.RunningService.Dto.Response.RunSummaryResponse;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.RunStatus;

import java.time.LocalDateTime;
import java.util.Map;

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
@Schema(description = "Sự kiện đẩy qua /user/queue/run-events")
public class RunEvent {

    private RunEventType type;

    @Schema(format = "uuid")
    private String runId;

    private RunStatus status;

    @Schema(description = "RUN_FINISHED: RunSummaryResponse; DEVICE_*: deviceConnected")
    private Map<String, Object> data;

    private LocalDateTime occurredAt;
}
