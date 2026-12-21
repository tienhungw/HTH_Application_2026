package DoAn2026.RunningService.Event;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.IdempotentEventHandler;
import DoAn2026.Common.Event.Payload.DevicePayloads.DeviceStatusChangedPayload;
import DoAn2026.Common.Event.Payload.DevicePayloads.TelemetryReceivedPayload;
import DoAn2026.RunningService.Service.RunTelemetryService;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * Event từ Device: dữ liệu cảm biến (nguồn GPS duy nhất) và trạng thái kết nối của thiết bị.
 * IdempotentEventHandler bọc mỗi event trong một transaction và bỏ qua event đã xử lý.
 */
@Component
@RequiredArgsConstructor
public class TelemetryListener {

    private static final String GROUP_ID = "running-service";

    private final IdempotentEventHandler eventHandler;
    private final RunTelemetryService telemetryService;

    // key = userId: các bản tin của một người cùng partition, đến đúng thứ tự
    @KafkaListener(topics = KafkaTopics.DEVICE_TELEMETRY_RECEIVED, groupId = GROUP_ID, concurrency = "6")
    public void onTelemetry(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.DEVICE_TELEMETRY_RECEIVED, TelemetryReceivedPayload.class,
                telemetryService::process);
    }

    @KafkaListener(topics = KafkaTopics.DEVICE_STATUS_CHANGED, groupId = GROUP_ID)
    public void onDeviceStatusChanged(EventEnvelope<Object> envelope) {
        eventHandler.handle(envelope, KafkaTopics.DEVICE_STATUS_CHANGED, DeviceStatusChangedPayload.class,
                telemetryService::onDeviceStatusChanged);
    }
}
