package DoAn2026.Common.Dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

/**
 * Chữ ký để app upload thẳng lên Cloudinary (tệp không đi qua server). Không bao giờ chứa apiSecret.
 * Chỉ gồm các trường mọi API chữ ký đều trả. Trường riêng của một loại chữ ký nằm ở lớp con trong service đó
 * (social: MediaUploadSignatureResponse cho media chat; user: AvatarUploadSignatureResponse cho avatar), dựng bằng
 * CloudinaryClient.sign(..., builder của lớp con).
 */
@Getter
@Setter
@NoArgsConstructor
@SuperBuilder
@Schema(description = "Chữ ký upload lên Cloudinary")
public class UploadSignatureResponse {

    private String cloudName;
    private String apiKey;
    private long timestamp;
    private String signature;

    @Schema(description = "Thư mục Cloudinary do server chọn theo mục đích upload; app upload đúng vào đây")
    private String folder;

    @Schema(example = "jpg,jpeg,png,webp")
    private String allowedFormats;

    @Schema(example = "https://api.cloudinary.com/v1_1/demo/image/upload")
    private String uploadUrl;
}
