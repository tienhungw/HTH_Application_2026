package DoAn2026.SocialService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.SocialPayloads.FriendRequestAcceptedPayload;
import DoAn2026.Common.Event.Payload.SocialPayloads.FriendRequestSentPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dựng payload và phát event của Social. Luôn publishAfterCommit để event chỉ đi ra khi dữ liệu đã lưu.
 */
@Component
@RequiredArgsConstructor
public class SocialEventPublisher {

    private final EventPublisher eventPublisher;

    public void publishFriendRequestSent(String requesterId, String targetId, LocalDateTime sentAt) {
        eventPublisher.publishAfterCommit(KafkaTopics.SOCIAL_FRIEND_REQUEST_SENT, requesterId.toString(),
                FriendRequestSentPayload.builder()
                        .requesterId(requesterId)
                        .targetId(targetId)
                        .sentAt(sentAt)
                        .build());
    }

    public void publishFriendRequestAccepted(String requesterId, String accepterId, LocalDateTime acceptedAt) {
        eventPublisher.publishAfterCommit(KafkaTopics.SOCIAL_FRIEND_REQUEST_ACCEPTED, requesterId.toString(),
                FriendRequestAcceptedPayload.builder()
                        .requesterId(requesterId)
                        .accepterId(accepterId)
                        .acceptedAt(acceptedAt)
                        .build());
    }
}
