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

    public EventPublisher(KafkaTemplate<String, Object> kafkaTemplate, String serviceName) {
        this.kafkaTemplate = kafkaTemplate;
        this.serviceName = serviceName;
    }

    public void publish(String topic, String key, Object payload) {
        EventEnvelope<Object> envelope = EventEnvelope.builder()
                .eventId(Ids.newId())
                .eventType(topic)
                .version(EventEnvelope.CURRENT_VERSION)
                .occurredAt(TimeUtils.now())
                .sourceService(serviceName)
                .correlationId(MDC.get(ApiConstants.MDC_CORRELATION_ID))
                .payload(payload)
                .build();

        ProducerRecord<String, Object> record = new ProducerRecord<>(topic, key, envelope);
        record.headers().add(HEADER_EVENT_ID, bytes(envelope.getEventId()));
        record.headers().add(HEADER_EVENT_TYPE, bytes(envelope.getEventType()));
        record.headers().add(HEADER_SOURCE_SERVICE, bytes(serviceName));

        kafkaTemplate.send(record).whenComplete((result, ex) -> {
            if (ex != null) {
                log.error("Failed to publish event {} to topic {} (key={})", envelope.getEventId(), topic, key, ex);
            }
        });
    }

    /**
     * Mọi service phải dùng hàm này khi phát event sau khi ghi database:
     * nếu đang trong transaction thì chỉ gửi sau khi commit thành công,
     * tránh trường hợp event đã gửi nhưng database bị rollback.
     */
    public void publishAfterCommit(String topic, String key, Object payload) {
        TransactionUtils.runAfterCommit(() -> publish(topic, key, payload));
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
