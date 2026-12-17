package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.CursorPageResponse;
import DoAn2026.SocialService.Dto.Request.SendMessageRequest;
import DoAn2026.SocialService.Dto.Request.UploadSignatureRequest;
import DoAn2026.SocialService.Dto.Response.CreationResult;
import DoAn2026.SocialService.Dto.Response.MediaUploadSignatureResponse;
import DoAn2026.SocialService.Dto.Response.MessageResponse;


/**
 * Tin nhắn trong cuộc trò chuyện. Gửi qua REST, nhận qua WebSocket STOMP.
 */
public interface MessageService {

    // Phân trang theo seq, items theo thứ tự cũ -> mới
    CursorPageResponse<MessageResponse> getMessages(String conversationId, Long beforeSeq, int limit);

    // created = false khi app gửi lại cùng clientMessageId (trả tin đã có)
    CreationResult<MessageResponse> sendMessage(String conversationId, SendMessageRequest request);

    MediaUploadSignatureResponse createMediaSignature(UploadSignatureRequest request);

    MessageResponse recallMessage(String messageId);

    // Đặt thẻ "Lời mời chạy" (tin INVITE của người mời) vào đoạn chat hai người; gọi trong transaction tạo lời mời
    void postRunInvitation(DoAn2026.SocialService.Entity.RunInvitation invitation);
}
