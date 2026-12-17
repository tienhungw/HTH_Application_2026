package DoAn2026.DeviceService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thống kê thiết bị cho trang quản trị")
public class DeviceStatisticsResponse {

    private long totalDevices;
    private long availableDevices;
    private long pairedDevices;
    private long disabledDevices;
    private long onlineDevices;
    private long offlineDevices;
    private long pairedOnlineDevices;

    @Schema(description = "Phần trăm thiết bị không bị vô hiệu đang online", example = "62.50")
    private BigDecimal onlineRate;

    @Schema(description = "Số thiết bị đang ghép từ 2 tài khoản trở lên (dùng chung)")
    private long multiPairedDevices;
}
