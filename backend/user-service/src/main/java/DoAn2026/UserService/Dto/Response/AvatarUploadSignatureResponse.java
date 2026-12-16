package DoAn2026.UserService.Dto.Response;

import DoAn2026.Common.Dto.UploadSignatureResponse;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Chữ ký upload avatar: thêm phép biến đổi Cloudinary tự cắt ảnh khi upload (app phải gửi đúng giá trị này).
 * Thứ tự trường JSON giữ như trước khi tách khỏi lớp chung.
 */
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@JsonPropertyOrder({"cloudName", "apiKey", "timestamp", "signature", "folder", "allowedFormats", "transformation",
        "uploadUrl"})
@Schema(description = "Chữ ký upload avatar lên Cloudinary")
public class AvatarUploadSignatureResponse extends UploadSignatureResponse {

    @Schema(description = "Cloudinary tự cắt ảnh khi upload", example = "c_fill,w_512,h_512")
    private String transformation;
}
