package DoAn2026.DeviceService.Dto.Request;

import DoAn2026.DeviceService.Enums.DeviceStatusAction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Vô hiệu hóa / bật lại thiết bị (thay PATCH .../disable và .../enable).
 * DISABLE bắt buộc lý do 5-500 ký tự như ReasonRequest (service kiểm tra, lỗi trả ở trường reason);
 * ENABLE lý do tùy chọn như EnableDeviceRequest cũ.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Vô hiệu hóa hoặc bật lại thiết bị")
public class DeviceStatusRequest {

    @Schema(description = "DISABLE: vô hiệu hóa (bắt buộc lý do); ENABLE: bật lại (lý do tùy chọn)", example = "DISABLE")
    @NotNull(message = "{validation.not_null}")
    private DeviceStatusAction action;

    @Schema(description = "Lý do; bắt buộc 5-500 ký tự khi DISABLE", example = "Thiết bị bị hỏng cảm biến")
    @Size(max = 500, message = "{validation.size.max}")
    private String reason;

    public void setReason(String reason) {
        this.reason = reason == null ? null : reason.trim();
    }
}
