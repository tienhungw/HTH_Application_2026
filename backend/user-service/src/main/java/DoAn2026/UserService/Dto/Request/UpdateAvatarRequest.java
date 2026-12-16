package DoAn2026.UserService.Dto.Request;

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
@Schema(description = "Kết quả upload ảnh lên Cloudinary (app nhận được sau khi upload bằng chữ ký)")
public class UpdateAvatarRequest {

    @Schema(description = "public_id Cloudinary trả về", example = "doan2026/avatars/3f2a.../abc123")
    @NotBlank(message = "{validation.required}")
    @Size(max = 255, message = "{validation.size.max}")
    private String publicId;

    @Schema(description = "secure_url Cloudinary trả về",
            example = "https://res.cloudinary.com/demo/image/upload/v1730000000/doan2026/avatars/3f2a.../abc123.jpg")
    @NotBlank(message = "{validation.required}")
    @Size(max = 500, message = "{validation.size.max}")
    @Pattern(regexp = "^https://.*", message = "{validation.url.invalid}")
    private String secureUrl;
}
