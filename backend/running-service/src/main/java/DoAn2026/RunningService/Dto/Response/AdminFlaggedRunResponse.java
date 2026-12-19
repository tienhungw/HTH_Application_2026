package DoAn2026.RunningService.Dto.Response;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.RunningService.Enums.RunStatus;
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
public class AdminFlaggedRunResponse {
    @Schema(format = "uuid")
    private String runId;
    @Schema(format = "uuid")
    private String userId;
    private RunStatus status;
    private boolean counted;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private double distanceMeters;
    private RunIntegrityStatus integrityStatus;
    private List<String> integrityReasons;
    private double suspectedDistanceMeters;
    private BigDecimal suspectedRatio;
    @Schema(format = "uuid")
    private String reviewedBy;
    private LocalDateTime reviewedAt;
}
