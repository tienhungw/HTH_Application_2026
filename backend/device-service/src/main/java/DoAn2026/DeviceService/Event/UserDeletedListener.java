package DoAn2026.DeviceService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.AuthPayloads.UserDeletedPayload;
import DoAn2026.Common.Event.ProcessedEvent;
import DoAn2026.Common.Event.ProcessedEventRepository;
import DoAn2026.DeviceService.Enums.DeviceHistoryReason;
import DoAn2026.DeviceService.Enums.PairingEndReason;
import DoAn2026.DeviceService.Exception.DeviceErrorCode;
import DoAn2026.DeviceService.Repository.DevicePairingRepository;
import DoAn2026.DeviceService.Service.Impl.DevicePairingManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Tài khoản bị xóa bên Auth: gỡ thiết bị để nó không bị "kẹt" với một tài khoản không còn tồn tại
 * và người khác nhận lại được.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserDeletedListener {

    private final DevicePairingRepository pairingRepository;
    private final DevicePairingManager pairingManager;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    // Lỗi database thì ném ra để Kafka thử lại; hết lượt thử message vào auth.user-deleted.DLT
    @Transactional
    @KafkaListener(topics = KafkaTopics.AUTH_USER_DELETED, groupId = "device-service")
    public void onUserDeleted(EventEnvelope<Object> envelope) {
        if (envelope == null || envelope.getEventId() == null) {
            log.warn("Ignoring {} message without eventId", KafkaTopics.AUTH_USER_DELETED);
            return;
        }
        // Kafka giao ít nhất một lần: event đã xử lý thì bỏ qua
        if (processedEventRepository.existsById(envelope.getEventId())) {
            return;
        }

        UserDeletedPayload payload = envelope.payloadAs(objectMapper, UserDeletedPayload.class);
        if (payload != null && payload.getUserId() != null) {
            // Gỡ ghép của tài khoản bị xóa (giải phóng một chỗ); đang dùng thiết bị thì phiên sử dụng cũng kết thúc
            pairingRepository.findByUserIdAndUnpairedAtIsNull(payload.getUserId()).ifPresent(pairing -> {
                pairingManager.unpair(pairing.getDeviceId(), payload.getUserId(), PairingEndReason.ACCOUNT_DELETED,
                        DeviceHistoryReason.ACCOUNT_DELETED, null, null, DeviceErrorCode.NO_DEVICE_PAIRED);
                log.info("Pairing of deleted account {} removed from device {}", payload.getUserId(), pairing.getDeviceId());
            });
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.getEventId())
                .topic(KafkaTopics.AUTH_USER_DELETED)
                .processedAt(TimeUtils.now())
                .build());
    }
}
