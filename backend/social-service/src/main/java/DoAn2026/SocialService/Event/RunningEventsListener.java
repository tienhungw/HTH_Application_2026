package DoAn2026.SocialService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.RunningPayloads.HealthAlertRaisedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import DoAn2026.SocialService.Enums.NotificationType;
import DoAn2026.SocialService.Service.NotificationService;
import DoAn2026.SocialService.Service.SosService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Event của Running Service: cảnh báo nhịp tim và SOS.
 */
@Component
@RequiredArgsConstructor
public class RunningEventsListener {

    private static final String GROUP_ID = "social-service";
    static final String REFERENCE_RUN = "RUN";

    private final IdempotentEventHandler eventHandler;
    private final NotificationService notificationService;
    private final SosService sosService;

    @KafkaListener(topics = KafkaTopics.HEALTH_ALERT_RAISED, groupId = GROUP_ID)
    public void onHealthAlert(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.HEALTH_ALERT_RAISED, HealthAlertRaisedPayload.class, payload ->
                notificationService.notify(List.of(payload.getUserId()), NotificationType.HEALTH_ALERT, null, REFERENCE_RUN,
                        payload.getRunId() == null ? null : payload.getRunId().toString(),
                        ClubEventsListener.params("heartRate", textOf(payload.getHeartRate()),
                                "threshold", textOf(payload.getThreshold())),
                        envelope.getEventId()));
    }

    // Kết luận của admin cho buổi chạy bị gắn cờ: báo người chạy (CLEARED hoặc CONFIRMED_CHEAT)
    @KafkaListener(topics = KafkaTopics.RUN_INTEGRITY_REVIEWED, groupId = GROUP_ID)
    public void onIntegrityReviewed(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_INTEGRITY_REVIEWED, RunIntegrityReviewedPayload.class, payload -> {
            if (payload.getUserId() == null || payload.getNewStatus() == null) {
                return;
            }
            boolean cheat = payload.getNewStatus() == RunIntegrityStatus.CONFIRMED_CHEAT;
            String note = payload.getNote() == null ? "" : payload.getNote();
            notificationService.notify(List.of(payload.getUserId()),
                    cheat ? NotificationType.RUN_INTEGRITY_CONFIRMED : NotificationType.RUN_INTEGRITY_CLEARED, null,
                    REFERENCE_RUN, payload.getRunId() == null ? null : payload.getRunId().toString(),
                    cheat ? ClubEventsListener.params("note", note) : ClubEventsListener.params(),
                    envelope.getEventId());
        });
    }

    /**
     * Không dùng IdempotentEventHandler: SMS gửi đi không rút lại được, nên bản ghi SOS được lưu và commit
     * trước khi gửi (xem SosServiceImpl.handleTriggered).
     */
    @KafkaListener(topics = KafkaTopics.SOS_TRIGGERED, groupId = GROUP_ID)
    public void onSosTriggered(EventEnvelope<Object> envelope) {
        sosService.handleTriggered(envelope);
    }

    private static String textOf(Integer value) {
        return value == null ? "" : value.toString();
    }
}
