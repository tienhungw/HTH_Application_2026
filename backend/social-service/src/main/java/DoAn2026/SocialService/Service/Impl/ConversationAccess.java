package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Exception.AppException;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.CloudinaryProperties;
import DoAn2026.SocialService.Entity.Conversation;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.ConversationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


/**
 * Phần dùng chung của chat và báo cáo tin nhắn: kiểm tra thành viên cuộc trò chuyện và thư mục media chat.
 */
@Component
@RequiredArgsConstructor
public class ConversationAccess {

    private final ConversationRepository conversationRepository;
    private final CloudinaryProperties cloudinaryProperties;

    // Không phải thành viên thì trả NOT_FOUND: không lộ cuộc trò chuyện có tồn tại hay không
    Conversation loadMember(String conversationId, String me) {
        return conversationRepository.findById(conversationId)
                .filter(c -> c.isParticipant(me))
                .orElseThrow(() -> new AppException(SocialErrorCode.CONVERSATION_NOT_FOUND));
    }

    // Khóa dòng: đánh dấu đã xem và gửi tin cùng lúc không ghi đè mốc của nhau
    Conversation loadMemberForUpdate(String conversationId, String me) {
        return conversationRepository.findByIdForUpdate(conversationId)
                .filter(c -> c.isParticipant(me))
                .orElseThrow(() -> new AppException(SocialErrorCode.CONVERSATION_NOT_FOUND));
    }

    // Chỉ kiểm tra thành viên, không ném lỗi: báo cáo tin nhắn cần trả REPORT_TARGET_INVALID thay vì NOT_FOUND
    boolean isMember(String conversationId, String me) {
        return conversationRepository.findById(conversationId).map(c -> c.isParticipant(me)).orElse(false);
    }

    String mediaFolder(String conversationId, String userId) {
        return cloudinaryProperties.getChatFolderPrefix() + "/" + conversationId + "/" + userId;
    }
}
