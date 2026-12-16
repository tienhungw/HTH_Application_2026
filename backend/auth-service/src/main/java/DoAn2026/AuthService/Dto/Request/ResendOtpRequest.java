package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Enums.OtpPurpose;
import DoAn2026.AuthService.Validator.ResendableOtpPurpose;
import DoAn2026.AuthService.Validator.ValidIdentifier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
@Schema(description = "Gửi lại mã OTP")
public class ResendOtpRequest {

    @Schema(description = "Email hoặc số điện thoại", example = "nguyenvana@gmail.com")
    @NotBlank(message = "{validation.required}")
    @Size(max = 255, message = "{validation.size.max}")
    @ValidIdentifier
    private String identifier;

    @Schema(description = "Mục đích: REGISTER hoặc RESET_PASSWORD", example = "REGISTER")
    @NotNull(message = "{validation.not_null}")
    @ResendableOtpPurpose
    private OtpPurpose purpose;
}
