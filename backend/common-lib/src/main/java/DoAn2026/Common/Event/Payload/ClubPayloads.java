package DoAn2026.Common.Event.Payload;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Payload của các event do Club Service phát.
 * Đây là hợp đồng giữa các service (kể cả service Python): không tự ý đổi tên trường.
 */
public final class ClubPayloads {
    private ClubPayloads() {}

    // club.request-submitted: người dùng xin lập CLB, Social báo cho admin
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubRequestSubmittedPayload {
        private String requestId;
        private String requesterId;
        private String clubName;
        private LocalDateTime submittedAt;
    }

    // club.request-reviewed: clubId null nếu bị từ chối
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubRequestReviewedPayload {
        private String requestId;
        private String clubId;
        private String clubName;
        private String requesterId;
        private boolean approved;
        private String reason;
        private String reviewedBy;
        private LocalDateTime reviewedAt;
    }

    // club.member-invited
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubMemberInvitedPayload {
        private String clubId;
        private String clubName;
        private String inviterId;
        private String inviteeId;
        private LocalDateTime invitedAt;
    }

    // club.event-submitted: reviewerIds là các Leader cần duyệt, để Social không phải hỏi ngược Club
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubEventSubmittedPayload {
        private String eventId;
        private String clubId;
        private String clubName;
        private String eventName;
        private String creatorId;
        private List<String> reviewerIds;
        private LocalDateTime submittedAt;
    }

    // club.event-published: recipientIds là các thành viên cần báo
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubEventPublishedPayload {
        private String eventId;
        private String clubId;
        private String clubName;
        private String eventName;
        private LocalDateTime startAt;
        private LocalDateTime endAt;
        private List<String> recipientIds;
    }

    /**
     * club.notification-requested: Club nhờ Social tạo thông báo trong app cho những loại chưa có topic riêng.
     * type là tên hằng của ClubNotificationType bên Club; Social tự thêm clubName, actorName vào params khi render.
     */
    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class ClubNotificationRequestedPayload {
        private String clubId;
        private String clubName;
        private String type;
        private String actorId;
        private List<String> recipientIds;
        private String referenceType;
        private String referenceId;
        private Map<String, String> params;
        private LocalDateTime occurredAt;
    }
}
