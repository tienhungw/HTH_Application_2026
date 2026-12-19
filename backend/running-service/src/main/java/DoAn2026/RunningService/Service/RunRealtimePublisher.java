package DoAn2026.RunningService.Service;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Utils.TransactionUtils;
import DoAn2026.RunningService.Dto.Realtime.LiveRunUpdate;
import DoAn2026.RunningService.Dto.Realtime.RunEvent;
import DoAn2026.RunningService.Enums.RunEventType;
import DoAn2026.RunningService.Enums.RunStatus;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;

/**
 * Lớp duy nhất đẩy dữ liệu qua STOMP. Luôn đẩy sau commit: không bao giờ cho app thấy dữ liệu chưa ghi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunRealtimePublisher {

    public static final String RUN_LIVE = "/queue/run-live";
    public static final String RUN_EVENTS = "/queue/run-events";
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};

    private final SimpMessagingTemplate messagingTemplate;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public void liveAfterCommit(String userId, LiveRunUpdate update) {
        TransactionUtils.runAfterCommit(() -> sendLive(userId, update));
    }

    // Gọi khi đã ở ngoài transaction (ví dụ bên trong một callback sau commit)
    public void sendLive(String userId, LiveRunUpdate update) {
        send(userId, RUN_LIVE, update);
    }

    public void eventAfterCommit(String userId, RunEventType type, String runId, RunStatus status, Object data) {
        RunEvent event = RunEvent.builder()
                .type(type)
                .runId(runId)
                .status(status)
                .data(data == null ? Map.of() : data instanceof Map<?, ?> ? cast(data) : objectMapper.convertValue(data, MAP))
                .occurredAt(TimeUtils.now(clock))
                .build();
        TransactionUtils.runAfterCommit(() -> send(userId, RUN_EVENTS, event));
    }

    private void send(String userId, String destination, Object payload) {
        try {
            messagingTemplate.convertAndSendToUser(userId, destination, payload);
        } catch (Exception e) {
            // App vẫn lấy được số liệu qua REST (API 2) khi mở lại: lỗi realtime không làm hỏng nghiệp vụ
            log.warn("Failed to push {} to user {}: {}", destination, userId, e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object data) {
        return (Map<String, Object>) data;
    }
}
