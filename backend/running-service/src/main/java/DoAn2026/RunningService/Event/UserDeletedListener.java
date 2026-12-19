package DoAn2026.RunningService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.RunningService.Service.RunSessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Xóa tài khoản: kết thúc buổi đang chạy (không phát run.completed) và xóa mọi buổi chạy, điểm GPS
 * (dữ liệu vị trí là dữ liệu cá nhân).
 */
@Component
@RequiredArgsConstructor
public class UserDeletedListener {

    private static final String GROUP_ID = "running-service";

    private final IdempotentEventHandler eventHandler;
    private final RunSessionService sessionService;

    @KafkaListener(topics = KafkaTopics.AUTH_USER_DELETED, groupId = GROUP_ID)
    public void onUserDeleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_DELETED, UserDeletedPayload.class,
                payload -> sessionService.deleteUserData(payload.getUserId()));
    }
}
