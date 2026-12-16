package DoAn2026.AuthService.Dto.Request;

import DoAn2026.AuthService.Validator.ValidIdentifier;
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
@Schema(description = "Đăng nhập bằng email hoặc số điện thoại")
public class LoginRequest {

    @Schema(description = "Email hoặc số điện thoại", example = "nguyenvana@gmail.com")
    @NotBlank(message = "{validation.required}")
    @Size(max = 255, message = "{validation.size.max}")
    @ValidIdentifier
    private String identifier;

    @Schema(description = "Mật khẩu", example = "Password123")
    @NotBlank(message = "{validation.required}")
    @Size(max = 64, message = "{validation.size.max}")
    private String password;
}
