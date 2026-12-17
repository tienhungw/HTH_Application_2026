package DoAn2026.DeviceService.Dto.Response;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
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
@Schema(description = "Bản tin cảm biến gần nhất (trong 60 giây)")
public class LatestTelemetryResponse {

    private String deviceCode;
    private DeviceConnectionStatus connectionStatus;

    @Schema(description = "Nhịp tim (bpm), null nếu chưa đo được", example = "72.5")
    private Double heartRate;

    @Schema(description = "null nếu chưa bắt được GPS", example = "21.0285")
    private Double latitude;

    @Schema(example = "105.8542")
    private Double longitude;

    @Schema(description = "Giờ đo trên thiết bị")
    private LocalDateTime recordedAt;

    @Schema(description = "Giờ server nhận")
    private LocalDateTime receivedAt;

    @Schema(description = "Thiết bị đã có tọa độ GPS hợp lệ trong bản tin gần nhất")
    private Boolean gpsReady;

    @Schema(description = "Thiết bị đã có nhịp tim hợp lệ trong bản tin gần nhất")
    private Boolean heartRateReady;

    @Schema(description = "Thiết bị đang được tài khoản khác dùng. Khi đó (hoặc khi bạn không phải người đang dùng) "
            + "heartRate, latitude, longitude là null để các tài khoản dùng chung không theo dõi vị trí của nhau")
    private Boolean inUseByAnotherAccount;
}
