package DoAn2026.RunningService.Dto.Request;

import DoAn2026.RunningService.Validator.CoordinatePair;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@CoordinatePair
@Schema(description = "Gửi SOS. Vị trí điện thoại chỉ dùng khi không chạy (đang chạy thì lấy vị trí thiết bị)")
public class SosRequest implements CoordinatePair.CoordinateFields {

    @Schema(description = "Vị trí điện thoại, đi cặp với longitude")
    @DecimalMin(value = "-90", message = "{running.validation.latitude}")
    @DecimalMax(value = "90", message = "{running.validation.latitude}")
    private Double latitude;

    @DecimalMin(value = "-180", message = "{running.validation.longitude}")
    @DecimalMax(value = "180", message = "{running.validation.longitude}")
    private Double longitude;

    @Schema(description = "Ghi chú ngắn gửi kèm")
    @Size(max = 200, message = "{running.validation.sos_note}")
    private String note;
}
