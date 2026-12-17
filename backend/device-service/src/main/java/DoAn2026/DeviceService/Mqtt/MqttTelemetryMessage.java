package DoAn2026.DeviceService.Mqtt;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * JSON firmware gửi lên devices/{code}/telemetry mỗi 2 giây. Trường nào chưa đo được thì null.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MqttTelemetryMessage {

    // ISO-8601 UTC, có thể thiếu nếu thiết bị chưa có giờ NTP/GPS
    private String timestamp;

    @JsonProperty("avg_bpm")
    private Double heartRate;

    private Double latitude;

    private Double longitude;
}
