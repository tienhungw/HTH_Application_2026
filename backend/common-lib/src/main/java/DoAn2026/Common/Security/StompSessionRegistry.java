package DoAn2026.Common.Security;

import DoAn2026.Common.Exception.SessionErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.handler.WebSocketHandlerDecoratorFactory;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Nhớ các phiên STOMP đang mở (sessionId -> userId, sid) để đóng phiên cũ khi tài khoản đăng nhập ở nơi khác
 * (event auth.session-replaced). Đăng ký làm decorator của WebSocket (configureWebSocketTransport) để giữ được
 * WebSocketSession, và truyền vào StompAuthChannelInterceptor để ghi sid lúc CONNECT.
 * Với STOMP qua WebSocket, simpSessionId trùng WebSocketSession.getId().
 *
 * Chỉ quản lý phiên của instance hiện tại: hệ thống chạy một instance mỗi service (simple broker).
 */
@Slf4j
public class StompSessionRegistry implements WebSocketHandlerDecoratorFactory {

    // Mã đóng WebSocket do ứng dụng tự định nghĩa (dải 4000-4999)
    public static final CloseStatus SESSION_REPLACED_CLOSE = new CloseStatus(4001, SessionErrorCode.SESSION_REPLACED.name());

    private final Map<String, WebSocketSession> sockets = new ConcurrentHashMap<>();
    private final Map<String, SessionInfo> sessions = new ConcurrentHashMap<>();
    private final ScheduledExecutorService closer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "stomp-session-closer");
        thread.setDaemon(true);
        return thread;
    });

    @Override
    public WebSocketHandler decorate(WebSocketHandler handler) {
        return new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                sockets.put(session.getId(), session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) throws Exception {
                sockets.remove(session.getId());
                sessions.remove(session.getId());
                super.afterConnectionClosed(session, closeStatus);
            }
        };
    }

    public void register(String sessionId, String userId, String sid) {
        if (sessionId != null && userId != null) {
            sessions.put(sessionId, new SessionInfo(userId, sid));
        }
    }

    public void unregister(String sessionId) {
        if (sessionId != null) {
            sessions.remove(sessionId);
        }
    }

    // Phiên của userId có sid khác currentSid (gồm cả phiên mở bằng token cũ chưa có sid)
    public List<String> sessionsToReplace(String userId, String currentSid) {
        return sessions.entrySet().stream()
                .filter(e -> e.getValue().userId.equals(userId))
                .filter(e -> !Objects.equals(e.getValue().sid, currentSid))
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Gửi khung ERROR (header message = SESSION_REPLACED, body JSON có code 2023) qua clientOutboundChannel,
     * rồi đóng WebSocket sau closeDelay để khung kịp tới client. Trả số phiên đã đóng.
     */
    public int closeReplaced(String userId, String currentSid, MessageChannel clientOutboundChannel, Duration closeDelay) {
        List<String> targets = sessionsToReplace(userId, currentSid);
        for (String sessionId : targets) {
            sessions.remove(sessionId);
            try {
                clientOutboundChannel.send(errorFrame(sessionId));
            } catch (Exception e) {
                log.debug("Could not send SESSION_REPLACED frame to session {}: {}", sessionId, e.getMessage());
            }
            closer.schedule(() -> close(sessionId), closeDelay.toMillis(), TimeUnit.MILLISECONDS);
        }
        if (!targets.isEmpty()) {
            log.info("Closed {} WebSocket session(s) of user {} replaced by a newer login", targets.size(), userId);
        }
        return targets.size();
    }

    private void close(String sessionId) {
        WebSocketSession socket = sockets.remove(sessionId);
        if (socket != null && socket.isOpen()) {
            try {
                socket.close(SESSION_REPLACED_CLOSE);
            } catch (Exception e) {
                log.debug("Could not close session {}: {}", sessionId, e.getMessage());
            }
        }
    }

    static org.springframework.messaging.Message<byte[]> errorFrame(String sessionId) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.ERROR);
        accessor.setMessage(SessionErrorCode.SESSION_REPLACED.name());
        accessor.setSessionId(sessionId);
        accessor.setContentType(MimeTypeUtils.APPLICATION_JSON);
        accessor.setLeaveMutable(true);
        byte[] body = ("{\"code\":" + SessionErrorCode.SESSION_REPLACED.getCode() + ",\"error\":\""
                + SessionErrorCode.SESSION_REPLACED.name() + "\"}").getBytes(StandardCharsets.UTF_8);
        return MessageBuilder.createMessage(body, accessor.getMessageHeaders());
    }

    private static final class SessionInfo {
        private final String userId;
        private final String sid;

        private SessionInfo(String userId, String sid) {
            this.userId = userId;
            this.sid = sid;
        }
    }
}
