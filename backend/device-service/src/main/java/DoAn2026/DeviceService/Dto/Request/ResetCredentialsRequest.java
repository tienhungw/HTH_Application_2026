package DoAn2026.DeviceService.Dto.Request;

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
@Schema(description = "Chọn thông tin cần cấp lại")
public class ResetCredentialsRequest {

    // Mã thiết bị là địa chỉ MAC nên không cấp lại được; chỉ còn mật khẩu MQTT
    @Schema(description = "Cấp lại mật khẩu MQTT (thiết bị bị ngắt, phải nạp lại firmware)", example = "true")
    @Builder.Default
    private Boolean resetMqttPassword = false;
}
