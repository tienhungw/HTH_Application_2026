package DoAn2026.ClubService.Event;

import DoAn2026.ClubService.Service.ClubUserCopyService;
import DoAn2026.ClubService.Service.UserDeletionService;
import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.AuthPayloads.AccountStatusChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserRegisteredPayload;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileUpdatedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Cập nhật bản sao người dùng từ event của Auth và User. Mỗi listener dùng IdempotentEventHandler:
 * một transaction, bỏ event đã xử lý, lỗi thì Kafka thử lại.
 */
@Component
@RequiredArgsConstructor
public class UserEventsListener {

    private static final String GROUP_ID = "club-service";

    private final IdempotentEventHandler eventHandler;
    private final ClubUserCopyService userCopyService;
    private final UserDeletionService userDeletionService;

    @KafkaListener(topics = KafkaTopics.AUTH_USER_REGISTERED, groupId = GROUP_ID)
    public void onUserRegistered(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_REGISTERED, UserRegisteredPayload.class,
                userCopyService::onRegistered);
    }

    @KafkaListener(topics = KafkaTopics.AUTH_ACCOUNT_STATUS_CHANGED, groupId = GROUP_ID)
    public void onAccountStatusChanged(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_ACCOUNT_STATUS_CHANGED, AccountStatusChangedPayload.class,
                userCopyService::onStatusChanged);
    }

    @KafkaListener(topics = KafkaTopics.USER_PROFILE_UPDATED, groupId = GROUP_ID)
    public void onProfileUpdated(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.USER_PROFILE_UPDATED, ProfileUpdatedPayload.class,
                userCopyService::onProfileUpdated);
    }

    @KafkaListener(topics = KafkaTopics.AUTH_USER_DELETED, groupId = GROUP_ID)
    public void onUserDeleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_DELETED, UserDeletedPayload.class,
                payload -> userDeletionService.onUserDeleted(payload.getUserId()));
    }
}
