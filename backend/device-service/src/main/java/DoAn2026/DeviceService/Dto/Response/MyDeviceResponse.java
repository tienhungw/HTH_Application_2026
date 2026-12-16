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
@Schema(description = "Thiết bị người dùng đang gắn")
public class MyDeviceResponse {

    @Schema(format = "uuid")
    private String deviceId;
    private String deviceCode;
    private String name;
    private String model;
    private String firmwareVersion;
    private DeviceConnectionStatus connectionStatus;

    @Schema(description = "Lần cuối nhận dữ liệu từ thiết bị")
    private LocalDateTime lastSeenAt;

    private LocalDateTime pairedAt;

    @Schema(description = "Số tài khoản đang ghép thiết bị này (kể cả bạn)", example = "2")
    private int pairedAccountCount;

    @Schema(description = "Số tài khoản tối đa được ghép một thiết bị", example = "3")
    private int maxPairings;

    @Schema(description = "Thiết bị đang được tài khoản khác dùng cho một buổi chạy (không cho biết là ai)")
    private boolean inUseByAnotherAccount;

    @Schema(description = "Bạn đang dùng thiết bị cho một buổi chạy")
    private boolean inUseByMe;
}
