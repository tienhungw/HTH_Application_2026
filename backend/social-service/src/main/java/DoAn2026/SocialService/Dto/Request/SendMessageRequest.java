package DoAn2026.SocialService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Enums.MessageType;
import DoAn2026.SocialService.Validator.ValidMessageShape;
import io.swagger.v3.oas.annotations.media.Schema;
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
@ValidMessageShape
@Schema(description = "Gửi tin nhắn")
public class SendMessageRequest {

    @Schema(format = "uuid", description = "UUID do app sinh; gửi lại cùng giá trị thì không tạo tin trùng")
    @NotNull(message = "{validation.not_null}")
    @ValidId
    private String clientMessageId;

    @NotNull(message = "{validation.not_null}")
    private MessageType type;

    @Schema(description = "TEXT: bắt buộc. Loại khác: để trống")
    private String content;

    @Schema(description = "IMAGE, VOICE: public_id Cloudinary trả về sau khi upload")
    @Size(max = 255, message = "{validation.size.max}")
    private String mediaPublicId;

    @Schema(description = "IMAGE, VOICE: secure_url Cloudinary trả về")
    @Size(max = 500, message = "{validation.size.max}")
    private String mediaUrl;

    @Schema(description = "VOICE: độ dài (giây)")
    private Integer mediaDurationSeconds;

    @Schema(format = "uuid", description = "ROUTE: buổi chạy của chính bạn muốn chia sẻ")
    @ValidId
    private String runId;
}
