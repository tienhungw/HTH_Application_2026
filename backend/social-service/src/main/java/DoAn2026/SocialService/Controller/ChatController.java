package DoAn2026.SocialService.Controller;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Dto.ApiResponse;
import DoAn2026.Common.Dto.CursorPageResponse;
import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.Common.Utils.MessageTranslator;
import DoAn2026.Common.Validator.ValidId;
import DoAn2026.SocialService.Dto.Request.MarkReadRequest;
import DoAn2026.SocialService.Dto.Request.OpenConversationRequest;
import DoAn2026.SocialService.Dto.Request.SendMessageRequest;
import DoAn2026.SocialService.Dto.Response.ConversationResponse;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.MessageResponse;
import DoAn2026.SocialService.Dto.Response.UnreadCountResponse;
import DoAn2026.SocialService.Service.ConversationService;
import DoAn2026.SocialService.Service.MessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;


@RestController
@RequestMapping(ApiConstants.API_BASE + "/chats")
@RequiredArgsConstructor
@Tag(name = "Chat", description = "Chat 1-1 với bạn bè. Gửi tin qua REST; nhận tin mới qua WebSocket STOMP "
        + "/ws/social, kênh /user/queue/messages.")
public class ChatController {

    private final ConversationService conversationService;
    private final MessageService messageService;
    private final MessageTranslator translator;

    @GetMapping("/conversations")
    @Operation(summary = "Hộp thư", description = "Các cuộc trò chuyện đã có tin, mới nhất trước, kèm số tin chưa đọc.")
    public ApiResponse<PageResponse<ConversationResponse>> conversations(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "{validation.min}") int page,
            @RequestParam(defaultValue = "20") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int size) {
        return ApiResponse.success(conversationService.getConversations(page, size),
                translator.get("social.chat.conversation.list.success"));
    }

    @PostMapping("/conversations")
    @Operation(summary = "Mở cuộc trò chuyện", description = "Chỉ với bạn bè. Đã có thì trả cuộc trò chuyện cũ.")
    public ApiResponse<ConversationResponse> open(@Valid @RequestBody OpenConversationRequest request) {
        return ApiResponse.success(conversationService.openConversation(request),
                translator.get("social.chat.conversation.success"));
    }

    @GetMapping("/conversations/{conversationId}")
    @Operation(summary = "Chi tiết cuộc trò chuyện")
    public ApiResponse<ConversationResponse> conversation(@PathVariable @ValidId String conversationId) {
        return ApiResponse.success(conversationService.getConversation(conversationId),
                translator.get("social.chat.conversation.success"));
    }

    @GetMapping("/conversations/{conversationId}/messages")
    @Operation(summary = "Tin nhắn",
            description = "Phân trang theo seq: lần đầu bỏ trống beforeSeq để lấy tin mới nhất; trang tiếp theo truyền "
                    + "beforeSeq = nextCursor. items theo thứ tự cũ -> mới.")
    public ApiResponse<CursorPageResponse<MessageResponse>> messages(
            @PathVariable @ValidId String conversationId,
            @Parameter(description = "Lấy các tin có seq nhỏ hơn giá trị này")
            @RequestParam(required = false) @Min(value = 1, message = "{validation.min}") Long beforeSeq,
            @RequestParam(defaultValue = "30") @Min(value = 1, message = "{validation.min}")
            @Max(value = 50, message = "{validation.max}") int limit) {
        return ApiResponse.success(messageService.getMessages(conversationId, beforeSeq, limit),
                translator.get("social.chat.message.list.success"));
    }

    @PostMapping("/conversations/{conversationId}/messages")
    @Operation(summary = "Gửi tin nhắn",
            description = "TEXT, IMAGE, VOICE (upload Cloudinary trước bằng chữ ký) hoặc ROUTE (chia sẻ buổi chạy). "
                    + "201 khi tạo tin mới; 200 khi gửi lại cùng clientMessageId (trả tin đã có).")
    public ResponseEntity<ApiResponse<MessageResponse>> send(@PathVariable @ValidId String conversationId,
                                                            @Valid @RequestBody SendMessageRequest request) {
        CreationResult<MessageResponse> result = messageService.sendMessage(conversationId, request);
        return ResponseEntity.status(result.isCreated() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.success(result.getBody(), translator.get("social.chat.message.sent.success")));
    }

    @PostMapping("/conversations/{conversationId}/read")
    @Operation(summary = "Đánh dấu đã xem",
            description = "Gửi seq của tin mới nhất đang hiển thị. Mốc không bao giờ lùi; đổi thì người kia nhận "
                    + "ReadReceiptEvent qua /user/queue/read-receipts.")
    public ApiResponse<Void> markRead(@PathVariable @ValidId String conversationId, @Valid @RequestBody MarkReadRequest request) {
        conversationService.markRead(conversationId, request.getSeq());
        return ApiResponse.success(null, translator.get("social.chat.read.success"));
    }

    @DeleteMapping("/messages/{messageId}")
    @Operation(summary = "Thu hồi tin nhắn",
            description = "Chỉ người gửi, trong thời gian cho phép (mặc định 15 phút). Nội dung bị xóa hẳn; cả hai người "
                    + "nhận sự kiện MESSAGE_RECALLED qua /user/queue/messages.")
    public ApiResponse<MessageResponse> recall(@PathVariable @ValidId String messageId) {
        return ApiResponse.success(messageService.recallMessage(messageId),
                translator.get("social.chat.message.recalled.success"));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Tổng tin chưa đọc", description = "Số cuộc trò chuyện còn tin chưa đọc và tổng số tin chưa đọc.")
    public ApiResponse<UnreadCountResponse> unreadCount() {
        return ApiResponse.success(conversationService.getUnreadCount(),
                translator.get("social.chat.unread_count.success"));
    }
}
