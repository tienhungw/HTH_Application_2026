package DoAn2026.Common.Event;

import DoAn2026.Common.Utils.TimeUtils;

import DoAn2026.Common.Constants.ApiConstants;
import DoAn2026.Common.Utils.Ids;
import DoAn2026.Common.Utils.TransactionUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Phát event lên Kafka, luôn bọc payload trong EventEnvelope. Bean do CommonKafkaAutoConfiguration tạo.
 * Key luôn là userId.toString() để giữ thứ tự event theo từng người dùng.
 */
@Slf4j
public class EventPublisher {

    public static final String HEADER_EVENT_ID = "eventId";
    public static final String HEADER_EVENT_TYPE = "eventType";
    public static final String HEADER_SOURCE_SERVICE = "sourceService";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final String serviceName;
    // null khi service không bật outbox (app.outbox.enabled)
    private final EventOutbox outbox;

    public EventPublisher(KafkaTemplate<String, Object> kafkaTemplate, String serviceName) {
        this(kafkaTemplate, serviceName, null);
    }

    public EventPublisher(KafkaTemplate<String, Object> kafkaTemplate, String serviceName, EventOutbox outbox) {
        this.kafkaTemplate = kafkaTemplate;
        this.serviceName = serviceName;
        this.outbox = outbox;
    }

    public void publish(String topic, String key, Object payload) {
        EventEnvelope<Object> envelope = envelope(topic, payload);
        kafkaTemplate.send(record(topic, key, envelope.getEventId(), serviceName, envelope)).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event {} to topic {} (key={})", envelope.getEventId(), topic, key, ex);
            }
        });
    }

    /**
     * Mọi service phải dùng hàm này khi phát event sau khi ghi database:
     * nếu đang trong transaction thì chỉ gửi sau khi commit thành công,
     * tránh trường hợp event đã gửi nhưng database bị rollback.
     * Service bật outbox thì event được ghi vào outbox_events trong cùng transaction rồi mới gửi, nên không mất
     * khi Kafka lỗi hoặc service bị tắt ngay sau commit.
     */
    public void publishAfterCommit(String topic, String key, Object payload) {
        if (outbox == null) {
            TransactionUtils.runAfterCommit(() -> publish(topic, key, payload));
            return;
        }
        outbox.save(topic, key, envelope(topic, payload));
        TransactionUtils.runAfterCommit(outbox::wakeUp);
    }

    private EventEnvelope<Object> envelope(String topic, Object payload) {
        return EventEnvelope.builder()
                .eventId(Ids.newId())
                .eventType(topic)
                .version(EventEnvelope.CURRENT_VERSION)
                .occurredAt(TimeUtils.now())
                .sourceService(serviceName)
                .correlationId(MDC.get(ApiConstants.MDC_CORRELATION_ID))
                .payload(payload)
                .build();
    }

    static ProducerRecord<String, Object> record(String topic, String key, String eventId, String sourceService,
                                                 Object envelope) {
        ProducerRecord<String, Object> record = new ProducerRecord<>(topic, key, envelope);
        record.headers().add(HEADER_EVENT_ID, bytes(eventId));
        record.headers().add(HEADER_EVENT_TYPE, bytes(topic));
        record.headers().add(HEADER_SOURCE_SERVICE, bytes(sourceService));
        return record;
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
