package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.UploadSignatureResponse;
import DoAn2026.Common.Exception.FieldValidationException;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.SocialService.Dto.Request.UploadSignatureRequest;
import DoAn2026.SocialService.Enums.UploadPurpose;
import DoAn2026.SocialService.Service.ArticleService;
import DoAn2026.SocialService.Service.MessageService;
import DoAn2026.SocialService.Service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Một chỗ xin chữ ký upload Cloudinary cho mọi mục đích của social-service (thay 3 endpoint cũ). Quyền, thư mục, định dạng
 * và giới hạn của từng mục đích nằm ở service tương ứng, giữ như trước.
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Upload", description = "Chữ ký để app upload thẳng lên Cloudinary (tệp không đi qua server)")
public class UploadController {

    private final MessageService messageService;
    private final ReportService reportService;
    private final ArticleService articleService;
    private final MessageTranslator translator;

    @PostMapping(ApiConstants.API_BASE + "/social/uploads/signature")
    @Operation(summary = "Chữ ký upload của người dùng",
            description = "purpose = CHAT_MEDIA: ảnh / tin nhắn thoại trong chat, cần conversationId (phải là thành viên) và "
                    + "kind (IMAGE / VOICE); app upload xong thì gửi tin với mediaPublicId, mediaUrl. Chữ ký CHAT_MEDIA "
                    + "có thêm resourceType (image / video) và maxFileSizeBytes (MediaUploadSignatureResponse). "
                    + "purpose = REPORT_ATTACHMENT: ảnh minh chứng, thư mục riêng của người gửi; jpg, jpeg, png, webp. "
                    + "Thay POST /chats/media/signature và POST /reports/attachments/signature.")
    public ApiResponse<? extends UploadSignatureResponse> userSignature(@Valid @RequestBody UploadSignatureRequest request) {
        return switch (request.getPurpose()) {
            case CHAT_MEDIA -> {
                requireField("conversationId", request.getConversationId());
                requireField("kind", request.getKind());
                yield ApiResponse.success(messageService.createMediaSignature(request),
                        translator.get("social.chat.media.signature.success"));
            }
            case REPORT_ATTACHMENT -> ApiResponse.success(reportService.createAttachmentSignature(),
                    translator.get("social.report.attachment_signature.success"));
            case ARTICLE_COVER -> throw new FieldValidationException("purpose", "social.validation.upload_purpose_not_allowed");
        };
    }

    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping(ApiConstants.ADMIN_BASE + "/social/uploads/signature")
    @Operation(summary = "Chữ ký upload của admin",
            description = "purpose = ARTICLE_COVER: ảnh bìa bài báo, thư mục doan2026/articles/{yyyy-MM}; jpg, jpeg, png, "
                    + "webp. Thay POST /admin/articles/cover/signature.")
    public ApiResponse<UploadSignatureResponse> adminSignature(@Valid @RequestBody UploadSignatureRequest request) {
        if (request.getPurpose() != UploadPurpose.ARTICLE_COVER) {
            throw new FieldValidationException("purpose", "social.validation.upload_purpose_not_allowed");
        }
        return ApiResponse.success(articleService.createCoverSignature(),
                translator.get("social.article.cover_signature.success"));
    }

    // Trước đây @NotNull ở MediaSignatureRequest; nay chỉ bắt buộc với CHAT_MEDIA, lỗi trả cùng dạng ở cùng trường
    private static void requireField(String field, Object value) {
        if (value == null) {
            throw new FieldValidationException(field, "validation.not_null");
        }
    }
}
