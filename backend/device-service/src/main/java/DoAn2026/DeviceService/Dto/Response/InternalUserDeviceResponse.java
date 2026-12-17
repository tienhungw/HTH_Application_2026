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
@Schema(description = "Thiết bị của một người dùng, cho Running Service quyết định lấy GPS từ đâu")
public class InternalUserDeviceResponse {

    private boolean paired;
    @Schema(format = "uuid")
    private String deviceId;
    private String deviceCode;
    private DeviceConnectionStatus connectionStatus;
    private LocalDateTime lastSeenAt;

    // Thiết bị đang được tài khoản khác giữ cho một buổi chạy (Running Service báo lỗi trước khi giữ)
    private boolean inUseByAnotherAccount;
}
