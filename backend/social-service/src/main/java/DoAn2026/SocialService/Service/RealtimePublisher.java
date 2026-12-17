package DoAn2026.SocialService.Service;

import DoAn2026.Common.Utils.TransactionUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.stereotype.Service;


/**
 * Lớp duy nhất đẩy dữ liệu qua STOMP. Chạy nhiều instance sau này chỉ cần đổi lớp này
 * (Redis pub/sub hoặc broker relay), không sửa nghiệp vụ.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimePublisher {

    public static final String MESSAGES = "/queue/messages";
    public static final String READ_RECEIPTS = "/queue/read-receipts";
    public static final String TYPING = "/queue/typing";
    public static final String NOTIFICATIONS = "/queue/notifications";
    public static final String ERRORS = "/queue/errors";

    private final SimpMessagingTemplate messagingTemplate;
    private final SimpUserRegistry userRegistry;

    public void send(String userId, String destination, Object payload) {
        try {
            messagingTemplate.convertAndSendToUser(userId.toString(), destination, payload);
        } catch (Exception e) {
            // Người nhận vẫn thấy dữ liệu khi mở lại app (lấy qua REST): lỗi realtime không làm hỏng nghiệp vụ
            log.warn("Failed to push {} to user {}: {}", destination, userId, e.getMessage());
        }
    }

    // Không bao giờ đẩy cho client dữ liệu chưa commit
    public void sendAfterCommit(String userId, String destination, Object payload) {
        TransactionUtils.runAfterCommit(() -> send(userId, destination, payload));
    }

    // Có ít nhất một phiên STOMP (một thiết bị đang mở app)
    public boolean isOnline(String userId) {
        return userRegistry.getUser(userId.toString()) != null;
    }
}
