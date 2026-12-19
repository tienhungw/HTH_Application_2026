package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.RunStatus;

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
@Schema(description = "Một lần chuyển trạng thái")
public class StatusLogResponse {

    private RunStatus fromStatus;

    private RunStatus toStatus;

    private String reason;

    private LocalDateTime at;
}
