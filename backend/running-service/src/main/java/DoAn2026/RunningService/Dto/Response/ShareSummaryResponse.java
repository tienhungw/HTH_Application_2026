package DoAn2026.RunningService.Dto.Response;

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
@Schema(description = "Tóm tắt để chia sẻ buổi chạy trong chat (hợp đồng với Social Service)")
public class ShareSummaryResponse {

    @Schema(format = "uuid")
    private String runId;

    @Schema(format = "uuid")
    private String ownerId;

    private long distanceMeters;

    private long durationSeconds;

    private Integer averagePaceSecondsPerKm;

    private LocalDateTime startedAt;

    @Schema(description = "Google Encoded Polyline, độ chính xác 1e-5")
    private String polyline;
}
