package DoAn2026.RunningService.Dto.Response;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.RunningService.Enums.FinishReason;
import DoAn2026.RunningService.Enums.RouteType;
import DoAn2026.RunningService.Enums.RunStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@SuperBuilder
@Schema(description = "Tóm tắt một buổi chạy (popup kết thúc, lịch sử)")
public class RunSummaryResponse {

    @Schema(format = "uuid")
    private String id;

    private RunStatus status;

    private FinishReason finishReason;

    @Schema(description = "Đủ 100 m và 60 giây mới tính vào thành tích")
    private boolean counted;

    private LocalDateTime startedAt;

    private LocalDateTime finishedAt;

    private long activeDurationSeconds;

    private double distanceMeters;

    private double averageSpeedKmh;

    private Integer averagePaceSecondsPerKm;

    private double maxSpeedKmh;

    private double calories;

    private Integer averageHeartRate;

    private Integer maxHeartRate;

    @Schema(description = "Tỉ lệ hoàn thành tuyến 0–1")
    private BigDecimal completionRatio;

    private RouteType routeType;

    @Schema(format = "uuid")
    private String routeId;

    @Schema(description = "CLEAN | SUSPECTED (bị gắn cờ nghi gian lận, vẫn tính thành tích) | CLEARED | CONFIRMED_CHEAT")
    private RunIntegrityStatus integrityStatus;

    @Schema(description = "Mã lý do nghi ngờ: IMPOSSIBLE_TRAVEL, SUSTAINED_HIGH_SPEED, SPEED_HEART_RATE_MISMATCH, "
            + "FREQUENT_JUMPS, UNREALISTIC_PACE")
    private List<String> integrityReasons;
}
