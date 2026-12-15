package DoAn2026.Common.Event.Payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Payload của các event do Social Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class SocialPayloads {
    private SocialPayloads() {}

    // social.friend-request-sent
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FriendRequestSentPayload {
        private String requesterId;
        private String targetId;
        private LocalDateTime sentAt;
    }

    // social.friend-request-accepted
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class FriendRequestAcceptedPayload {
        private String requesterId;
        private String accepterId;
        private LocalDateTime acceptedAt;
    }
}
