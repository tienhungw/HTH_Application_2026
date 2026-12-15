package DoAn2026.Common.Event;

import DoAn2026.Common.Utils.TimeUtils;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.function.Consumer;

/**
 * Khuôn xử lý chung cho mọi listener: một transaction, bỏ qua event đã xử lý, đọc payload,
 * xử lý, rồi ghi processed_events cùng transaction. Xử lý lỗi thì rollback cả việc đánh dấu,
 * để Kafka gửi lại và xử lý lại từ đầu.
 * Bean do CommonEventAutoConfiguration tạo cho service có JPA.
 */
@Slf4j
@RequiredArgsConstructor
public class IdempotentEventHandler {

    private final ProcessedEventRepository processedEventRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public <P> void handle(EventEnvelope<Object> envelope, String topic, Class<P> payloadType, Consumer<P> handler) {
        if (envelope == null || envelope.getEventId() == null) {
            log.warn("Ignoring {} message without eventId", topic);
            return;
        }
        // Kafka giao ít nhất một lần: event đã xử lý thì bỏ qua
        if (processedEventRepository.existsById(envelope.getEventId())) {
            log.debug("Skipping duplicate event {} on {}", envelope.getEventId(), topic);
            return;
        }

        P payload = envelope.payloadAs(objectMapper, payloadType);
        if (payload == null) {
            log.warn("Ignoring {} event {} without payload", topic, envelope.getEventId());
        } else {
            handler.accept(payload);
        }

        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(envelope.getEventId())
                .topic(topic)
                .processedAt(TimeUtils.now())
                .build());
    }
}
