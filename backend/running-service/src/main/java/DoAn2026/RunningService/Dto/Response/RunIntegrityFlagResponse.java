package DoAn2026.RunningService.Dto.Response;

import DoAn2026.RunningService.Enums.IntegrityReason;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Một khoảng nghi ngờ của buổi chạy")
public class RunIntegrityFlagResponse {
    private IntegrityReason reason;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Double avgSpeedKmh;
    private Double maxSpeedKmh;
    private Double avgHeartRate;
    @Schema(description = "Quãng đường đã tính nằm trong khoảng nghi ngờ (m)")
    private double distanceMeters;
    private String detail;
}
