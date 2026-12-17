package DoAn2026.SocialService.Service.Impl;

import DoAn2026.Common.Utils.TimeUtils;
import DoAn2026.Common.Exception.AppException;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.SocialService.Entity.Message;
import DoAn2026.SocialService.Entity.SocialUser;
import DoAn2026.SocialService.Enums.ReportType;
import DoAn2026.SocialService.Exception.SocialErrorCode;
import DoAn2026.SocialService.Repository.MessageRepository;
import DoAn2026.SocialService.Repository.SocialUserRepository;
import DoAn2026.SocialService.Service.UserCopyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Kiểm tra đối tượng bị báo cáo và chụp lại nội dung lúc gửi: người bị báo cáo có thể thu hồi tin, đổi tên
 * hay xóa tài khoản trước khi admin xem. Mọi trường hợp sai đều trả REPORT_TARGET_INVALID (không trả
 * USER_NOT_FOUND / MESSAGE_NOT_FOUND) để không dùng API báo cáo dò được tin nhắn hay người dùng.
 * Khi có Club Service chỉ cần sửa nhánh REPORT_CLUB ở đây.
 */
@Component
@RequiredArgsConstructor
public class ReportTargetResolver {

    private final SocialUserRepository socialUserRepository;
    private final MessageRepository messageRepository;
    private final ConversationAccess conversationAccess;
    private final UserCopyService userCopyService;

    /**
     * @return bản chụp lưu vào target_snapshot; null với FEEDBACK, COMPLAINT
     */
    public Map<String, Object> resolve(ReportType type, String targetId, String me) {
        return switch (type) {
            case FEEDBACK, COMPLAINT -> null;
            case REPORT_USER -> userSnapshot(parse(targetId), me);
            case REPORT_MESSAGE -> messageSnapshot(parse(targetId), me);
            // Club Service chưa có: chỉ kiểm tra định dạng
            case REPORT_CLUB -> snapshot("clubId", parse(targetId).toString());
        };
    }

    private Map<String, Object> userSnapshot(String userId, String me) {
        if (userId.equals(me)) {
            throw invalid();
        }
        SocialUser user = socialUserRepository.findById(userId).orElseThrow(ReportTargetResolver::invalid);
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("displayName", userCopyService.displayNameOf(user));
        snapshot.put("avatarUrl", user.getAvatarUrl());
        snapshot.put("accountStatus", user.getAccountStatus() == null ? null : user.getAccountStatus().name());
        return snapshot;
    }

    // Chỉ báo cáo được tin mình đã nhận (không phải tin của chính mình), trong cuộc trò chuyện của mình
    private Map<String, Object> messageSnapshot(String messageId, String me) {
        Message message = messageRepository.findById(messageId).orElseThrow(ReportTargetResolver::invalid);
        if (!conversationAccess.isMember(message.getConversationId(), me)
                || message.getSenderId().equals(me)
                || message.isRecalled()) {
            throw invalid();
        }
        SocialUser sender = userCopyService.load(List.of(message.getSenderId())).get(message.getSenderId());
        // Lưu dạng chuỗi: jsonb không phụ thuộc cách Hibernate serialize ID/LocalDateTime
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("messageId", message.getId().toString());
        snapshot.put("conversationId", message.getConversationId().toString());
        snapshot.put("senderId", message.getSenderId().toString());
        snapshot.put("senderName", userCopyService.displayNameOf(sender));
        snapshot.put("type", message.getType().name());
        snapshot.put("content", message.getContent());
        snapshot.put("mediaUrl", message.getMediaUrl());
        snapshot.put("createdAt", message.getCreatedAt() == null ? null : TimeUtils.toOffset(message.getCreatedAt()).toString());
        return snapshot;
    }

    private static String parse(String targetId) {
        try {
            return Ids.normalize(targetId == null ? "" : targetId.trim());
        } catch (IllegalArgumentException e) {
            throw invalid();
        }
    }

    private static Map<String, Object> snapshot(String key, Object value) {
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put(key, value);
        return snapshot;
    }

    private static AppException invalid() {
        return new AppException(SocialErrorCode.REPORT_TARGET_INVALID);
    }
}
