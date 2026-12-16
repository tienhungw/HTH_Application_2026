package DoAn2026.DeviceService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Enums.DeviceConnectionStatus;
import DoAn2026.Common.Event.EventPublisher;
import DoAn2026.Common.Event.Payload.DevicePayloads.DeviceStatusChangedPayload;
import DoAn2026.Common.Event.Payload.DevicePayloads.LocationAnomalyPayload;
import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Dựng payload và phát event của Device. Key là userId (không phải deviceId) để mọi điểm đo của
 * cùng một người vào cùng partition, Running Service nhận đúng thứ tự kể cả khi người đó đổi thiết bị.
 */
@Component
@RequiredArgsConstructor
public class DeviceEventPublisher {

    private final EventPublisher eventPublisher;

    // Telemetry không ghi database nên phát ngay, không chờ commit
    public void publishTelemetry(TelemetryReceivedPayload payload) {
        eventPublisher.publish(KafkaTopics.DEVICE_TELEMETRY_RECEIVED, payload.getUserId().toString(), payload);
    }

    // Key = userId như telemetry: Running xử lý theo thứ tự cùng các bản tin của người đó
    public void publishLocationAnomaly(LocationAnomalyPayload payload) {
        eventPublisher.publish(KafkaTopics.DEVICE_LOCATION_ANOMALY, payload.getUserId().toString(), payload);
    }

    public void publishStatusChanged(String userId, String deviceId, String deviceCode, DeviceConnectionStatus status,
                                     DeviceHistoryReason reason, LocalDateTime lastSeenAt) {
        eventPublisher.publishAfterCommit(KafkaTopics.DEVICE_STATUS_CHANGED, userId.toString(),
                DeviceStatusChangedPayload.builder()
                        .userId(userId)
                        .deviceId(deviceId)
                        .deviceCode(deviceCode)
                        .status(status)
                        .reason(reason.name())
                        .lastSeenAt(lastSeenAt)
                        .changedAt(TimeUtils.now())
                        .build());
    }
}
