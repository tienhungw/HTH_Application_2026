package DoAn2026.RunningService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.AuthPayloads.SessionReplacedPayload;
import DoAn2026.Common.Security.BlockingTokenRevocationChecker;
import DoAn2026.Common.Security.StompSessionRegistry;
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
 * Buổi chạy và phiên giữ thiết bị KHÔNG bị dừng: người đăng nhập sau mở app vẫn thấy buổi chạy qua
 * GET /api/v1/runs/current và kết nối lại /ws/running để nhận realtime.
 * Lấy sid hiện hành từ Redis (không tin hẳn newSid của event) để event đến muộn không đóng nhầm phiên mới.
 * Không cần chống trùng: đóng phiên lặp lại không có tác dụng phụ.
 */
@Slf4j
@Component
public class SessionReplacedListener {

    private static final String GROUP_ID = "running-service";
    // Chờ khung ERROR tới client rồi mới đóng socket
    private static final Duration CLOSE_DELAY = Duration.ofSeconds(1);

    private final StompSessionRegistry sessionRegistry;
    private final BlockingTokenRevocationChecker revocationChecker;
    private final MessageChannel clientOutboundChannel;
    private final ObjectMapper objectMapper;

    public SessionReplacedListener(StompSessionRegistry sessionRegistry,
                                   BlockingTokenRevocationChecker revocationChecker,
                                   @Qualifier("clientOutboundChannel") MessageChannel clientOutboundChannel,
                                   ObjectMapper objectMapper) {
        this.sessionRegistry = sessionRegistry;
        this.revocationChecker = revocationChecker;
        this.clientOutboundChannel = clientOutboundChannel;
        this.objectMapper = objectMapper;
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
    }
}
