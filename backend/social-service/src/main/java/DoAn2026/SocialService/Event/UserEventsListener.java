package DoAn2026.SocialService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.AuthPayloads.AccountStatusChangedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserRegisteredPayload;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileUpdatedPayload;
import DoAn2026.SocialService.Repository.FriendshipRepository;
import DoAn2026.SocialService.Repository.NotificationRepository;
import DoAn2026.SocialService.Repository.PushTokenRepository;
import DoAn2026.SocialService.Repository.RunInvitationRepository;
import DoAn2026.SocialService.Service.UserCopyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * Cập nhật bản sao người dùng từ event của Auth và User. Mỗi listener dùng IdempotentEventHandler:
 * một transaction, bỏ event đã xử lý, lỗi thì Kafka thử lại.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserEventsListener {

    private static final String GROUP_ID = "social-service";

    private final IdempotentEventHandler eventHandler;
    private final UserCopyService userCopyService;
    private final FriendshipRepository friendshipRepository;
    private final RunInvitationRepository runInvitationRepository;
    private final PushTokenRepository pushTokenRepository;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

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

    /**
     * Xóa quan hệ bạn bè, token push và thông báo của người bị xóa, hủy lời mời chạy đang chờ. Giữ bản sao (DELETED) và tin nhắn cũ:
     * người kia vẫn đọc được lịch sử chat, tên hiển thị "Người dùng đã xóa tài khoản".
     */
    @KafkaListener(topics = KafkaTopics.AUTH_USER_DELETED, groupId = GROUP_ID)
    public void onUserDeleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.AUTH_USER_DELETED, UserDeletedPayload.class, payload -> {
            if (!userCopyService.onDeleted(payload.getUserId())) {
                return;
            }
            int friendships = friendshipRepository.deleteAllByUser(payload.getUserId());
            runInvitationRepository.cancelAllPendingOf(payload.getUserId(), TimeUtils.now(clock));
            pushTokenRepository.deleteByUserId(payload.getUserId());
            int notifications = notificationRepository.deleteByRecipientId(payload.getUserId());
            log.info("Social data of deleted user {} cleaned up ({} friendship rows, {} notifications)",
                    payload.getUserId(), friendships, notifications);
        });
    }
}
