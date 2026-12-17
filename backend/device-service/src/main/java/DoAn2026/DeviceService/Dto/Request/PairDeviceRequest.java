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
@Schema(description = "Nhận thiết bị bằng mã thiết bị hth-<MAC> in trên nhãn dán")
public class PairDeviceRequest {

    // Chấp nhận chữ hoa và dấu phân cách MAC (:, -, khoảng trắng); service chuẩn hóa lại trước khi so
    @Schema(description = "Mã thiết bị (không phân biệt hoa thường, có thể có dấu : - giữa các byte MAC)",
            example = "hth-246f28abcdef")
    @NotBlank(message = "{validation.required}")
    @Size(max = 32, message = "{validation.size.max}")
    @Pattern(regexp = "^[Hh][Tt][Hh]-([0-9A-Fa-f]{2}[:\\- ]?){5}[0-9A-Fa-f]{2}$",
            message = "{validation.device_code.invalid}")
    private String deviceCode;
}
