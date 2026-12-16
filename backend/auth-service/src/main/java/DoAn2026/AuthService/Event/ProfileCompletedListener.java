package DoAn2026.AuthService.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.AuthService.Repository.AccountRepository;
import DoAn2026.Common.Constants.KafkaTopics;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.UserPayloads.ProfileCompletedPayload;
import DoAn2026.Common.Event.ProcessedEvent;
import DoAn2026.Common.Event.ProcessedEventRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * User Service báo người dùng đã nhập hồ sơ lần đầu: Auth bật cờ profileCompleted để
 * lần đăng nhập sau app không hiện lại màn hình nhập hồ sơ.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProfileCompletedListener {

    private final AccountRepository accountRepository;
    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    // Lỗi database thì ném ra để Kafka thử lại; hết lượt thử message vào user.profile-completed.DLT
    @Transactional
    @KafkaListener(topics = KafkaTopics.USER_PROFILE_COMPLETED, groupId = "auth-service")
    public void onProfileCompleted(EventEnvelope<Object> envelope) {
        if (envelope == null || envelope.getEventId() == null) {
            log.warn("Ignoring {} message without eventId", KafkaTopics.USER_PROFILE_COMPLETED);
            return;
        }
        // Kafka giao ít nhất một lần: event đã xử lý thì bỏ qua
        if (processedEventRepository.existsById(envelope.getEventId())) {
            return;
        }

        ProfileCompletedPayload payload = envelope.payloadAs(objectMapper, ProfileCompletedPayload.class);
        if (payload != null && payload.getUserId() != null) {
            // Tài khoản có thể đã bị xóa trước khi event tới: chỉ đánh dấu đã xử lý
            accountRepository.findById(payload.getUserId()).ifPresent(account -> {
                if (!account.isProfileCompleted()) {
                    account.setProfileCompleted(true);
                }
            });
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.getEventId())
                .topic(KafkaTopics.USER_PROFILE_COMPLETED)
                .processedAt(TimeUtils.now())
                .build());
    }
}
