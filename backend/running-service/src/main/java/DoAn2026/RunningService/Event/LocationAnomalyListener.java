package DoAn2026.RunningService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.RunningService.Repository.RunRepository;
import DoAn2026.RunningService.Service.RunIntegrityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * device.location-anomaly (IMPOSSIBLE_TRAVEL khi thiết bị đang được giữ cho một buổi chạy): gắn cờ đúng buổi chạy đó.
 * Khóa dòng buổi chạy để không ghi đè cập nhật của luồng telemetry.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LocationAnomalyListener {

    private static final String GROUP_ID = "running-service";

    private final IdempotentEventHandler eventHandler;
    private final RunRepository runRepository;
    private final RunIntegrityService integrityService;

    @KafkaListener(topics = KafkaTopics.DEVICE_LOCATION_ANOMALY, groupId = GROUP_ID)
    public void onLocationAnomaly(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.DEVICE_LOCATION_ANOMALY, LocationAnomalyPayload.class, payload -> {
            if (payload.getRunId() == null || payload.getUserId() == null) {
                return;
            }
            runRepository.lockById(payload.getRunId())
                    .filter(run -> run.getUserId().equals(payload.getUserId()))
                    .filter(run -> payload.getDeviceId() == null || payload.getDeviceId().equals(run.getDeviceId()))
                    .ifPresentOrElse(run -> integrityService.onLocationAnomaly(run, payload),
                            () -> log.info("Location anomaly for unknown run {}", payload.getRunId()));
        });
    }
}
