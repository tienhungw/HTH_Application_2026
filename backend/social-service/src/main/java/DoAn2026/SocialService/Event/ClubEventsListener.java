package DoAn2026.SocialService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubEventPublishedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubEventSubmittedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubMemberInvitedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubNotificationRequestedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubRequestReviewedPayload;
import DoAn2026.Common.Event.Payload.ClubPayloads.ClubRequestSubmittedPayload;
import DoAn2026.SocialService.Configuration.SocialServiceProperties.PushProperties;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Repository.SocialUserRepository;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.UserCopyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSource;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Biến event của Club Service thành thông báo. eventId của envelope làm sourceEventId: Kafka giao lại
 * thì mỗi người vẫn chỉ có một thông báo. Người nhận chưa có bản sao thì notify tự bỏ qua, không thử lại.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClubEventsListener {

    private static final String GROUP_ID = "social-service";
    static final String REFERENCE_CLUB = "CLUB";
    static final String REFERENCE_CLUB_REQUEST = "CLUB_REQUEST";
    static final String REFERENCE_CLUB_EVENT = "CLUB_EVENT";
    // Một CLB lớn có thể có hàng nghìn thành viên: chia lô để truy vấn IN và lô INSERT không quá lớn
    static final int RECIPIENT_BATCH_SIZE = 500;
    static final String TYPE_PREFIX = "CLUB_";

    private final IdempotentEventHandler eventHandler;
    private final NotificationService notificationService;
    private final UserCopyService userCopyService;
    private final SocialUserRepository socialUserRepository;
    private final MessageSource messageSource;
    private final PushProperties pushProperties;

    @KafkaListener(topics = KafkaTopics.CLUB_REQUEST_SUBMITTED, groupId = GROUP_ID)
    public void onRequestSubmitted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_REQUEST_SUBMITTED, ClubRequestSubmittedPayload.class, payload ->
                notificationService.notify(socialUserRepository.findActiveAdminIds(), NotificationType.CLUB_REQUEST_SUBMITTED,
                        payload.getRequesterId(), REFERENCE_CLUB_REQUEST, idOf(payload.getRequestId()),
                        params("actorName", actorName(payload.getRequesterId()), "clubName", payload.getClubName()),
                        envelope.getEventId()));
    }

    @KafkaListener(topics = KafkaTopics.CLUB_REQUEST_REVIEWED, groupId = GROUP_ID)
    public void onRequestReviewed(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_REQUEST_REVIEWED, ClubRequestReviewedPayload.class, payload -> {
            if (payload.isApproved()) {
                notificationService.notify(List.of(payload.getRequesterId()), NotificationType.CLUB_REQUEST_APPROVED,
                        payload.getReviewedBy(), REFERENCE_CLUB, idOf(payload.getClubId()),
                        params("clubName", payload.getClubName()), envelope.getEventId());
            } else {
                notificationService.notify(List.of(payload.getRequesterId()), NotificationType.CLUB_REQUEST_REJECTED,
                        payload.getReviewedBy(), REFERENCE_CLUB_REQUEST, idOf(payload.getRequestId()),
                        params("clubName", payload.getClubName(), "reason", payload.getReason()), envelope.getEventId());
            }
        });
    }

    @KafkaListener(topics = KafkaTopics.CLUB_MEMBER_INVITED, groupId = GROUP_ID)
    public void onMemberInvited(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_MEMBER_INVITED, ClubMemberInvitedPayload.class, payload ->
                notificationService.notify(List.of(payload.getInviteeId()), NotificationType.CLUB_MEMBER_INVITED,
                        payload.getInviterId(), REFERENCE_CLUB, idOf(payload.getClubId()),
                        params("actorName", actorName(payload.getInviterId()), "clubName", payload.getClubName()),
                        envelope.getEventId()));
    }

    @KafkaListener(topics = KafkaTopics.CLUB_EVENT_SUBMITTED, groupId = GROUP_ID)
    public void onEventSubmitted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_EVENT_SUBMITTED, ClubEventSubmittedPayload.class, payload ->
                notificationService.notify(listOrEmpty(payload.getReviewerIds()), NotificationType.CLUB_EVENT_SUBMITTED,
                        payload.getCreatorId(), REFERENCE_CLUB_EVENT, idOf(payload.getEventId()),
                        params("clubName", payload.getClubName(), "eventName", payload.getEventName(),
                                "actorName", actorName(payload.getCreatorId())),
                        envelope.getEventId()));
    }

    @KafkaListener(topics = KafkaTopics.CLUB_EVENT_PUBLISHED, groupId = GROUP_ID)
    public void onEventPublished(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_EVENT_PUBLISHED, ClubEventPublishedPayload.class, payload -> {
            List<String> recipients = listOrEmpty(payload.getRecipientIds());
            Map<String, String> params = params("clubName", payload.getClubName(), "eventName", payload.getEventName());
            for (int from = 0; from < recipients.size(); from += RECIPIENT_BATCH_SIZE) {
                List<String> batch = recipients.subList(from, Math.min(from + RECIPIENT_BATCH_SIZE, recipients.size()));
                notificationService.notify(batch, NotificationType.CLUB_EVENT_PUBLISHED, null, REFERENCE_CLUB_EVENT,
                        idOf(payload.getEventId()), params, envelope.getEventId());
            }
        });
    }

    /**
     * Một topic chung cho các thông báo CLB chưa có topic riêng. Club có thể thêm loại mới trước khi Social cập nhật:
     * loại chưa biết thì chỉ log WARN và ghi processed_events, không ném lỗi (ném lỗi chỉ khiến Kafka thử lại vô ích).
     */
    @KafkaListener(topics = KafkaTopics.CLUB_NOTIFICATION_REQUESTED, groupId = GROUP_ID)
    public void onNotificationRequested(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.CLUB_NOTIFICATION_REQUESTED, ClubNotificationRequestedPayload.class, payload -> {
            NotificationType type = clubTypeOf(payload.getType());
            if (type == null) {
                log.warn("Ignoring club notification of unknown type {} (event {})", payload.getType(), envelope.getEventId());
                return;
            }
            Map<String, String> params = new HashMap<>();
            if (payload.getParams() != null) {
                payload.getParams().forEach((k, v) -> params.put(k, v == null ? "" : v));
            }
            params.put("clubName", payload.getClubName() == null ? "" : payload.getClubName());
            if (payload.getActorId() != null) {
                params.put("actorName", actorName(payload.getActorId()));
            }
            localizeParams(params);
            notificationService.notify(listOrEmpty(payload.getRecipientIds()), type, payload.getActorId(),
                    payload.getReferenceType(), payload.getReferenceId(), params, envelope.getEventId());
        });
    }

    static NotificationType clubTypeOf(String clubType) {
        if (clubType == null) {
            return null;
        }
        try {
            return NotificationType.valueOf(TYPE_PREFIX + clubType);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    // Mã vai trò và lý do trống được dịch một lần lúc tạo, theo ngôn ngữ mặc định của push (như trạng thái báo cáo)
    private void localizeParams(Map<String, String> params) {
        Locale locale = Locale.forLanguageTag(pushProperties.getDefaultLanguage());
        String role = params.get("role");
        if (role != null && !role.isBlank()) {
            params.put("role", messageSource.getMessage("club.role." + role, null, role, locale));
        }
        if (params.containsKey("reason") && params.get("reason").isBlank()) {
            params.put("reason", messageSource.getMessage("club.reason.none", null, "", locale));
        }
        // Mã lý do gian lận (IMPOSSIBLE_TRAVEL,SUSTAINED_HIGH_SPEED...) -> câu ngắn đã dịch
        String reasons = params.get("reasons");
        if (reasons != null && !reasons.isBlank()) {
            List<String> texts = new ArrayList<>();
            for (String code : reasons.split(",")) {
                texts.add(messageSource.getMessage("integrity.reason." + code.trim(), null, code.trim(), locale));
            }
            params.put("reasons", String.join(", ", texts));
        }
    }

    private String actorName(String userId) {
        if (userId == null) {
            return "";
        }
        return userCopyService.displayNameOf(userCopyService.load(List.of(userId)).get(userId));
    }

    private static List<String> listOrEmpty(List<String> ids) {
        return ids == null ? List.of() : ids;
    }

    private static String idOf(String id) {
        return id == null ? null : id.toString();
    }

    // Map.of không nhận null (ví dụ reason trống): tự dựng map, giá trị null thành chuỗi rỗng
    static Map<String, String> params(String... keyValues) {
        Map<String, String> params = new HashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            params.put(keyValues[i], keyValues[i + 1] == null ? "" : keyValues[i + 1]);
        }
        return params;
    }
}
