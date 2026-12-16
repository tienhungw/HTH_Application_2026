package DoAn2026.UserService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.RunIntegrityStatus;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunIntegrityReviewedPayload;
import DoAn2026.UserService.Repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * run.integrity-reviewed: admin kết luận buổi chạy gian lận thì trừ quãng đường và số buổi khỏi tổng (đã cộng lúc
 * run.completed), bỏ kết luận thì cộng lại. Chỉ buổi counted mới từng được cộng. Dựa vào previousStatus -> newStatus
 * và IdempotentEventHandler (theo eventId) nên không trừ hai lần; running-service không phát event khi kết luận giữ nguyên.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunIntegrityReviewedListener {

    private final IdempotentEventHandler eventHandler;
    private final UserProfileRepository userProfileRepository;

    @KafkaListener(topics = KafkaTopics.RUN_INTEGRITY_REVIEWED, groupId = "user-service")
    public void onReviewed(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_INTEGRITY_REVIEWED, RunIntegrityReviewedPayload.class,
                this::apply);
    }

    void apply(RunIntegrityReviewedPayload payload) {
        if (!payload.isCounted() || payload.getUserId() == null || payload.getDistanceMeters() < 0) {
            return;
        }
        boolean wasCheat = payload.getPreviousStatus() == RunIntegrityStatus.CONFIRMED_CHEAT;
        boolean isCheat = payload.getNewStatus() == RunIntegrityStatus.CONFIRMED_CHEAT;
        if (!wasCheat && isCheat) {
            userProfileRepository.decrementRunStats(payload.getUserId(), payload.getDistanceMeters());
            log.info("Run {} confirmed as cheat: removed {} m from user {}", payload.getRunId(),
                    payload.getDistanceMeters(), payload.getUserId());
        } else if (wasCheat && !isCheat) {
            userProfileRepository.incrementRunStats(payload.getUserId(), payload.getDistanceMeters());
            log.info("Run {} cleared: added back {} m to user {}", payload.getRunId(), payload.getDistanceMeters(),
                    payload.getUserId());
        }
    }
}
