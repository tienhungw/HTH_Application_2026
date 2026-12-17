package DoAn2026.DeviceService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
@Schema(description = "Đăng ký thiết bị mới vào hệ thống")
public class CreateDeviceRequest {

    @Schema(description = "Mã thiết bị hth-<MAC> firmware in ra Serial khi khởi động (chấp nhận chữ hoa, dấu : -)",
            example = "hth-246f28abcdef")
    @NotBlank(message = "{validation.required}")
    @Size(max = 32, message = "{validation.size.max}")
    @Pattern(regexp = "^[Hh][Tt][Hh]-([0-9A-Fa-f]{2}[:\\- ]?){5}[0-9A-Fa-f]{2}$",
            message = "{validation.device_code.invalid}")
    private String deviceCode;

    @Schema(description = "Tên hiển thị", example = "Vòng tay số 01")
    @NotBlank(message = "{validation.required}")
    @Size(min = 2, max = 100, message = "{validation.size}")
    private String name;

    @Schema(description = "Model phần cứng (tùy chọn)", example = "ESP32-MAX30102-NEO-M8N")
    @Size(max = 50, message = "{validation.size.max}")
    private String model;

    @Schema(description = "Phiên bản firmware (tùy chọn)", example = "1.0.0")
    @Size(max = 30, message = "{validation.size.max}")
    private String firmwareVersion;
}
