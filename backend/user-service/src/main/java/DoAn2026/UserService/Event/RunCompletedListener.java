package DoAn2026.UserService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.RunningPayloads.RunCompletedPayload;
import DoAn2026.UserService.Exception.ProfileNotYetCreatedException;
import DoAn2026.UserService.Repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Cộng dồn quãng đường và số buổi chạy để hiển thị trên hồ sơ mà không phải gọi Running Service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunCompletedListener {

    private final IdempotentEventHandler eventHandler;
    private final UserProfileRepository userProfileRepository;

    @KafkaListener(topics = KafkaTopics.RUN_COMPLETED, groupId = "user-service")
    public void onRunCompleted(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.RUN_COMPLETED, RunCompletedPayload.class, payload -> {
            if (payload.getDistanceMeters() < 0) {
                log.warn("Ignoring run {} with negative distance {}", payload.getRunId(), payload.getDistanceMeters());
                return;
            }
            int updated = userProfileRepository.incrementRunStats(payload.getUserId(), payload.getDistanceMeters());
            if (updated == 0) {
                throw new ProfileNotYetCreatedException(payload.getUserId());
            }
        });
    }
}
