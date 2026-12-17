package DoAn2026.SocialService.Dto.Request;

import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Enums.MediaKind;
import DoAn2026.SocialService.Enums.UploadPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


/**
 * Xin chữ ký upload (thay POST /chats/media/signature, /reports/attachments/signature, /admin/articles/cover/signature).
 * conversationId và kind bắt buộc khi purpose = CHAT_MEDIA (UploadController kiểm tra, lỗi ở đúng trường).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Xin chữ ký upload lên Cloudinary")
public class UploadSignatureRequest {

    @Schema(description = "Người dùng: CHAT_MEDIA hoặc REPORT_ATTACHMENT; admin: ARTICLE_COVER", example = "CHAT_MEDIA")
    @NotNull(message = "{validation.not_null}")
    private UploadPurpose purpose;

    @Schema(format = "uuid", description = "Chỉ CHAT_MEDIA: cuộc trò chuyện sẽ gửi tệp")
    @ValidId
    private String conversationId;

    @Schema(description = "Chỉ CHAT_MEDIA: IMAGE hoặc VOICE")
    private MediaKind kind;
}
