package DoAn2026.RunningService.Dto.Realtime;

import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.RunningService.Enums.AlertPhase;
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
@Schema(description = "Số liệu buổi chạy đẩy qua /user/queue/run-live mỗi 5 giây")
public class LiveRunUpdate {

    @Schema(format = "uuid")
    private String runId;

    private RunStatus status;

    @Schema(description = "Vị trí hiện tại (theo thiết bị)")
    private Double latitude;

    private Double longitude;

    private double distanceMeters;

    @Schema(description = "Thời gian chạy, không tính lúc tạm dừng")
    private long activeDurationSeconds;

    private double averageSpeedKmh;

    @Schema(description = "Null khi chưa chạy được 50 m")
    private Integer averagePaceSecondsPerKm;

    @Schema(description = "Theo 30 giây gần nhất")
    private Double currentSpeedKmh;

    private Integer currentPaceSecondsPerKm;

    private double calories;

    private Integer heartRate;

    private double remainingMeters;

    @Schema(description = "0–1: quãng đường đã chạy / quãng đường tuyến")
    private double progress;

    @Schema(description = "Khoảng cách thẳng tới điểm cuối tuyến")
    private Double distanceToFinishMeters;

    private boolean deviceConnected;

    @Schema(description = "Ngưỡng cảnh báo nhịp tim của buổi chạy")
    private Integer heartRateThreshold;

    @Schema(description = "Cảnh báo nhịp tim đang mở, null nếu không có")
    private HeartRateAlertInfo heartRateAlert;

    @Schema(description = "MONITORING, ALERTING, COOLDOWN, MUTED, SOS_SENT")
    private AlertPhase alertPhase;

    @Schema(description = "Số lần bỏ lỡ cảnh báo liên tục (5 lần thì tự gửi SOS)")
    private int consecutiveMisses;

    private LocalDateTime serverTime;

    @Schema(description = "Trạng thái nghi gian lận, để mở lại app vẫn thấy cảnh báo (CLEAN | SUSPECTED ...)")
    private RunIntegrityStatus integrityStatus;
}
