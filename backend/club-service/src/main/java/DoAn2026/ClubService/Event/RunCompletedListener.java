package DoAn2026.ClubService.Event;

import DoAn2026.ClubService.Service.EventProgressService;
import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityFlaggedPayload;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Buổi chạy kết thúc (Running Service) -> cộng vào các sự kiện CLB người chạy đang tham gia.
 * IdempotentEventHandler: cùng eventId giao lại thì bỏ qua; club_event_runs chặn thêm trường hợp cùng runId.
 */
@Component
@RequiredArgsConstructor
public class RunCompletedListener {

    private static final String GROUP_ID = "club-service";

    private final IdempotentEventHandler eventHandler;
    private final EventProgressService eventProgressService;

    @KafkaListener(topics = KafkaTopics.RUN_COMPLETED, groupId = GROUP_ID)
    public void onRunCompleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_COMPLETED, RunCompletedPayload.class, eventProgressService::applyRun);
    }

    @KafkaListener(topics = KafkaTopics.RUN_INTEGRITY_FLAGGED, groupId = GROUP_ID)
    public void onIntegrityFlagged(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_INTEGRITY_FLAGGED, RunIntegrityFlaggedPayload.class,
                eventProgressService::applyIntegrityFlagged);
    }

    @KafkaListener(topics = KafkaTopics.RUN_INTEGRITY_REVIEWED, groupId = GROUP_ID)
    public void onIntegrityReviewed(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_INTEGRITY_REVIEWED, RunIntegrityReviewedPayload.class,
                eventProgressService::applyIntegrityReviewed);
    }
}
