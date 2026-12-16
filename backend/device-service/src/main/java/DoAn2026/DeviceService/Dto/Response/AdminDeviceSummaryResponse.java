package DoAn2026.DeviceService.Dto.Response;

import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.DeviceService.Enums.DeviceLifecycleStatus;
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
@Schema(description = "Một dòng trong danh sách thiết bị của quản trị viên")
public class AdminDeviceSummaryResponse {

    @Schema(format = "uuid")
    private String deviceId;
    private String deviceCode;
    private String name;
    private String model;
    private DeviceLifecycleStatus lifecycleStatus;
    private DeviceConnectionStatus connectionStatus;
    private LocalDateTime lastSeenAt;
    @Schema(format = "uuid")
    private String ownerUserId;

    @Schema(description = "Tên người đang giữ thiết bị; null nếu không lấy được từ User Service")
    private String ownerDisplayName;

    private LocalDateTime pairedAt;
    private LocalDateTime createdAt;

    // ownerUserId/ownerDisplayName/pairedAt: tài khoản ghép sớm nhất trong các tài khoản đang ghép
    private int pairedAccountCount;
}
