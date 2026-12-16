package DoAn2026.AuthService.Dto.Request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
@Schema(description = "Xác nhận đổi email bằng OTP gửi tới email mới")
public class ConfirmEmailChangeRequest {

    @Schema(description = "Mã OTP 6 chữ số", example = "123456")
    @NotBlank(message = "{validation.required}")
    @Pattern(regexp = "^[0-9]{6}$", message = "{validation.otp.invalid}")
    private String otp;
}
