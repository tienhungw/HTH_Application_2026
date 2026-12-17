package DoAn2026.SocialService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.AuthPayloads.SessionReplacedPayload;
import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.StompSessionRegistry;
import DoAn2026.SocialService.Service.PushService;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.MessageChannel;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * auth.session-replaced: tài khoản vừa đăng nhập ở nơi khác. Gửi khung STOMP ERROR (message SESSION_REPLACED) rồi
 * đóng mọi WebSocket của tài khoản mở bằng phiên cũ.
 * Xóa push token của phiên cũ: bảng push_tokens không gắn với phiên đăng nhập, nên xóa mọi token của tài khoản
 * có last_used_at trước thời điểm đổi phiên; token app phiên mới đăng ký sau thời điểm đó được giữ lại.
 * Lấy sid hiện hành từ Redis (không tin hẳn newSid của event) để event đến muộn không đóng nhầm phiên mới.
 * Không cần chống trùng: đóng phiên và xóa token lặp lại không có tác dụng phụ.
 */
@Slf4j
@Component
public class SessionReplacedListener {

    private static final String GROUP_ID = "social-service";
    // Chờ khung ERROR tới client rồi mới đóng socket
    private static final Duration CLOSE_DELAY = Duration.ofSeconds(1);

    private final StompSessionRegistry sessionRegistry;
    private final BlockingTokenRevocationChecker revocationChecker;
    private final MessageChannel clientOutboundChannel;
    private final ObjectMapper objectMapper;
    private final PushService pushService;

    public SessionReplacedListener(StompSessionRegistry sessionRegistry,
                                   BlockingTokenRevocationChecker revocationChecker,
                                   @Qualifier("clientOutboundChannel") MessageChannel clientOutboundChannel,
                                   ObjectMapper objectMapper,
                                   PushService pushService) {
        this.sessionRegistry = sessionRegistry;
        this.revocationChecker = revocationChecker;
        this.clientOutboundChannel = clientOutboundChannel;
        this.objectMapper = objectMapper;
        this.pushService = pushService;
    }

    @KafkaListener(topics = KafkaTopics.AUTH_SESSION_REPLACED, groupId = GROUP_ID)
    public void onSessionReplaced(EventEnvelope<Object> envelope) {
        SessionReplacedPayload payload = envelope == null ? null : envelope.payloadAs(objectMapper, SessionReplacedPayload.class);
        if (payload == null || payload.getAccountId() == null) {
            return;
        }
        String current = revocationChecker.activeSession(payload.getAccountId());
        if (current == null) {
            current = payload.getNewSid();
        }
        sessionRegistry.closeReplaced(payload.getAccountId(), current, clientOutboundChannel, CLOSE_DELAY);
        if (payload.getReplacedAt() != null) {
            pushService.removeTokensBefore(payload.getAccountId(), payload.getReplacedAt());
        }
    }
}
