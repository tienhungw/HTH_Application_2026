package DoAn2026.DeviceService.Mqtt;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * JSON trên devices/{code}/status: online (retain, sau khi kết nối), heartbeat (mỗi 5 giây),
 * offline (Last Will hoặc firmware gửi khi tắt chủ động).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MqttStatusMessage {

    public static final String ONLINE = "online";
    public static final String OFFLINE = "offline";
    public static final String HEARTBEAT = "heartbeat";

    private String status;

    // Chỉ có trong bản tin online
    private String firmware;
}
