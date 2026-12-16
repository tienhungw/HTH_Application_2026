package DoAn2026.DeviceService.Dto.Response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Chỉ trả khi admin tạo thiết bị hoặc cấp lại mật khẩu MQTT. Server không lưu mật khẩu nên không xem lại được.
 * Không có mã ghép nối riêng: người dùng ghép nối bằng chính deviceCode (in lên nhãn dán).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Thông tin bí mật của thiết bị, chỉ hiển thị một lần")
public class DeviceCredentialsResponse {

    @Schema(format = "uuid")
    private String deviceId;

    @Schema(description = "Mã thiết bị; in lên nhãn dán, người dùng nhập mã này để ghép nối", example = "hth-246f28abcdef")
    private String deviceCode;

    private String name;

    @Schema(description = "Thông tin cấu hình thiết bị (lệnh Serial config set ... hoặc mục Nâng cao của cổng cấu hình)")
    private MqttConnectionInfo mqtt;

    @Schema(description = "Nhắc lưu mật khẩu MQTT ngay vì chỉ hiển thị một lần")
    private String warning;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class MqttConnectionInfo {
        @Schema(example = "mqtt.example.com")
        private String host;
        @Schema(example = "8883")
        private int port;
        @Schema(description = "true: thiết bị phải kết nối TLS (config set mqtt_tls on); false: demo LAN cổng 1883",
                example = "true")
        private boolean tls;
        private String clientId;
        private String username;
        private String password;
        private String telemetryTopic;
        private String statusTopic;
    }
}
