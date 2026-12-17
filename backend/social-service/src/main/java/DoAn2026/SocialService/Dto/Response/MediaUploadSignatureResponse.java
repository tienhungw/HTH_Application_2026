package DoAn2026.SocialService.Dto.Response;

import DoAn2026.Common.Dto.UploadSignatureResponse;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Chữ ký upload media chat (ảnh hoặc ghi âm): thêm loại tài nguyên Cloudinary và giới hạn dung lượng app tự kiểm tra.
 * Thứ tự trường JSON giữ như trước khi tách khỏi lớp chung.
 */
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@JsonPropertyOrder({"cloudName", "apiKey", "timestamp", "signature", "folder", "resourceType", "allowedFormats",
        "maxFileSizeBytes", "uploadUrl"})
@Schema(description = "Chữ ký upload media chat lên Cloudinary")
public class MediaUploadSignatureResponse extends UploadSignatureResponse {

    @Schema(description = "image: ảnh; video: ghi âm (Cloudinary lưu âm thanh dưới loại video)", example = "image")
    private String resourceType;

    @Schema(description = "App tự kiểm tra trước khi upload", example = "10485760")
    private long maxFileSizeBytes;
}
