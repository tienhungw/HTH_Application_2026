package DoAn2026.UserService.Dto.Request;

import DoAn2026.Common.Validator.VietnamPhone;
import DoAn2026.UserService.Validator.TrimmedLength;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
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
@Schema(description = "Liên hệ khẩn cấp")
public class EmergencyContactRequest {

    @Schema(description = "Tên người liên hệ", example = "Nguyễn Thị B")
    @NotBlank(message = "{validation.required}")
    @TrimmedLength(min = 2, max = 100, message = "{validation.size}")
    private String contactName;

    @Schema(description = "Số điện thoại Việt Nam, khác số của chính bạn", example = "0987654321")
    @NotBlank(message = "{validation.required}")
    @VietnamPhone
    private String phoneNumber;

    @Schema(description = "Quan hệ (tùy chọn)", example = "Mẹ")
    @Size(max = 30, message = "{validation.size.max}")
    private String relationship;

    @Schema(description = "Đặt làm liên hệ mặc định (người được báo đầu tiên). Bỏ trống coi như false. "
            + "Khi sửa, gửi false cho liên hệ đang mặc định sẽ bị bỏ qua: muốn đổi thì đặt liên hệ khác làm mặc định.",
            example = "true")
    private Boolean isDefault;
}
