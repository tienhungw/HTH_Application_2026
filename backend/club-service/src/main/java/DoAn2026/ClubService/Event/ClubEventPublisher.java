package DoAn2026.ClubService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubInvitation;
import DoAn2026.ClubService.Entity.ClubRequest;
import DoAn2026.ClubService.Enums.ClubNotificationType;
import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubEventPublishedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubEventSubmittedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubMemberInvitedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubNotificationRequestedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubRequestReviewedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubRequestSubmittedPayload;
import DoAn2026.Common.Utils.Ids;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dựng payload và phát event của Club. Luôn publishAfterCommit để event chỉ đi ra khi dữ liệu đã lưu.
 * Key là clubId để giữ thứ tự event của một CLB; riêng club.request-* dùng requestId (CLB chưa tồn tại).
 */
@Component
@RequiredArgsConstructor
public class ClubEventPublisher {

    public static final String REFERENCE_CLUB = "CLUB";
    static final int MAX_RECIPIENTS_PER_MESSAGE = 500;

    private final EventPublisher eventPublisher;
    private final Clock clock;

    public void publishRequestSubmitted(ClubRequest request) {
        eventPublisher.publishAfterCommit(KafkaTopics.CLUB_REQUEST_SUBMITTED, request.getId().toString(),
                ClubRequestSubmittedPayload.builder()
                        .requestId(request.getId())
                        .requesterId(request.getRequesterId())
                        .clubName(request.getName())
                        .submittedAt(TimeUtils.now(clock))
                        .build());
    }

    // clubId null khi bị từ chối
    public void publishRequestReviewed(ClubRequest request) {
        boolean approved = request.getClubId() != null;
        eventPublisher.publishAfterCommit(KafkaTopics.CLUB_REQUEST_REVIEWED, request.getId().toString(),
                ClubRequestReviewedPayload.builder()
                        .requestId(request.getId())
                        .clubId(request.getClubId())
                        .clubName(request.getName())
                        .requesterId(request.getRequesterId())
                        .approved(approved)
                        .reason(approved ? null : request.getRejectReason())
                        .reviewedBy(request.getReviewedBy())
                        .reviewedAt(request.getReviewedAt())
                        .build());
    }

    public void publishMemberInvited(Club club, ClubInvitation invitation) {
        eventPublisher.publishAfterCommit(KafkaTopics.CLUB_MEMBER_INVITED, club.getId().toString(),
                ClubMemberInvitedPayload.builder()
                        .clubId(club.getId())
                        .clubName(club.getName())
                        .inviterId(invitation.getInviterId())
                        .inviteeId(invitation.getInviteeId())
                        .invitedAt(invitation.getCreatedAt())
                        .build());
    }

    // Collaborator tạo sự kiện: Social báo cho Leader duyệt (reviewerIds kèm sẵn để Social không phải hỏi ngược Club)
    public void publishEventSubmitted(Club club, ClubEvent event, Collection<String> reviewerIds) {
        eventPublisher.publishAfterCommit(KafkaTopics.CLUB_EVENT_SUBMITTED, club.getId().toString(),
                ClubEventSubmittedPayload.builder()
                        .eventId(event.getId())
                        .clubId(club.getId())
                        .clubName(club.getName())
                        .eventName(event.getName())
                        .creatorId(event.getCreatorId())
                        .reviewerIds(List.copyOf(reviewerIds))
                        .submittedAt(TimeUtils.now(clock))
                        .build());
    }

    // Sự kiện được đăng: Social báo cho các thành viên (trừ người tạo); Social tự chia lô người nhận
    public void publishEventPublished(Club club, ClubEvent event, Collection<String> memberIds) {
        List<String> recipients = memberIds.stream().filter(id -> !id.equals(event.getCreatorId())).toList();
        if (recipients.isEmpty()) {
            return;
        }
        eventPublisher.publishAfterCommit(KafkaTopics.CLUB_EVENT_PUBLISHED, club.getId().toString(),
                ClubEventPublishedPayload.builder()
                        .eventId(event.getId())
                        .clubId(club.getId())
                        .clubName(club.getName())
                        .eventName(event.getName())
                        .startAt(event.getStartAt())
                        .endAt(event.getEndAt())
                        .recipientIds(recipients)
                        .build());
    }

    /**
     * Nhờ Social tạo thông báo cho các loại chưa có topic riêng. Bỏ actor khỏi người nhận (không tự báo cho mình);
     * không còn ai nhận thì không phát. Khóa params theo bảng ở README (mục Thông báo), ví dụ ROLE_CHANGED -> role,
     * EVENT_REJECTED -> eventName, reason; Social tự thêm clubName, actorName.
     */
    public void notify(Club club, ClubNotificationType type, String actorId, Collection<String> recipients,
                       String referenceType, String referenceId, Map<String, String> params) {
        Set<String> targets = new LinkedHashSet<>(recipients);
        targets.remove(null);
        if (actorId != null) {
            targets.remove(actorId);
        }
        // CLB đông người: chia nhiều message để mỗi message (và lô INSERT bên Social) không quá lớn
        List<String> all = List.copyOf(targets);
        for (int from = 0; from < all.size(); from += MAX_RECIPIENTS_PER_MESSAGE) {
            List<String> batch = all.subList(from, Math.min(from + MAX_RECIPIENTS_PER_MESSAGE, all.size()));
            eventPublisher.publishAfterCommit(KafkaTopics.CLUB_NOTIFICATION_REQUESTED, club.getId().toString(),
                    ClubNotificationRequestedPayload.builder()
                            .clubId(club.getId())
                            .clubName(club.getName())
                            .type(type.name())
                            .actorId(actorId)
                            .recipientIds(List.copyOf(batch))
                            .referenceType(referenceType)
                            .referenceId(referenceId)
                            .params(params == null ? Map.of() : new HashMap<>(params))
                            .occurredAt(TimeUtils.now(clock))
                            .build());
        }
    }

    // Thông báo của phần 6A đều trỏ tới chính CLB
    public void notify(Club club, ClubNotificationType type, String actorId, Collection<String> recipients,
                       Map<String, String> params) {
        notify(club, type, actorId, recipients, REFERENCE_CLUB, club.getId().toString(), params);
    }

    public void notify(Club club, ClubNotificationType type, String actorId, Collection<String> recipients) {
        notify(club, type, actorId, recipients, null);
    }
}
