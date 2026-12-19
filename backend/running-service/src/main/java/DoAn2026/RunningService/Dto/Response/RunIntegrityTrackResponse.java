package DoAn2026.RunningService.Dto.Response;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.RunningService.Enums.RunStatus;
import DoAn2026.RunningService.Client.DeviceClient;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Đường chạy và các khoảng nghi ngờ: cho admin (kèm lịch sử thiết bị) và cho leader CLB (qua API nội bộ, club-service
 * kiểm tra quyền trước). Không mở cho mọi thành viên.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunIntegrityTrackResponse {
    @Schema(format = "uuid")
    private String runId;
    @Schema(format = "uuid")
    private String userId;
    @Schema(format = "uuid")
    private String deviceId;
    private RunStatus status;
    private boolean counted;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private double distanceMeters;
    private long activeDurationSeconds;
    private Double averageSpeedKmh;
    private Integer averageHeartRate;
    private RunIntegrityStatus integrityStatus;
    private List<String> integrityReasons;
    private double suspectedDistanceMeters;
    private BigDecimal suspectedRatio;
    @Schema(format = "uuid")
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private String reviewNote;
    @Schema(description = "GeoJSON LineString đường đã chạy")
    private Map<String, Object> trackGeometry;
    @Schema(description = "GeoJSON LineString tuyến được gợi ý")
    private Map<String, Object> routeGeometry;
    private List<RunIntegrityFlagResponse> flags;
    @Schema(description = "Chỉ cho admin: các lần IMPOSSIBLE_TRAVEL của thiết bị quanh thời gian buổi chạy (±1 giờ), "
            + "kể cả ngoài buổi chạy. Rỗng nếu Device Service không trả lời")
    private List<DeviceClient.DeviceAnomaly> deviceAnomalies;
}
