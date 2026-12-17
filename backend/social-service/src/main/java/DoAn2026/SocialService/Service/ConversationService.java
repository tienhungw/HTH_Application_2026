package DoAn2026.SocialService.Service;

import DoAn2026.Common.Dto.PageResponse;
import DoAn2026.SocialService.Dto.Request.OpenConversationRequest;
import DoAn2026.SocialService.Dto.Response.ConversationResponse;
import DoAn2026.SocialService.Dto.Response.UnreadCountResponse;


/**
 * Hộp thư chat 1-1: danh sách, mở cuộc trò chuyện, đã xem, số chưa đọc.
 */
public interface ConversationService {

    PageResponse<ConversationResponse> getConversations(int page, int size);

    ConversationResponse openConversation(OpenConversationRequest request);

    ConversationResponse getConversation(String conversationId);

    // Mốc đã xem chỉ tăng; đổi thì báo cho người kia qua /queue/read-receipts
    void markRead(String conversationId, long seq);

    UnreadCountResponse getUnreadCount();
}
