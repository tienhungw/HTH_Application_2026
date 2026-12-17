package DoAn2026.Common.Event;

import lombok.AllArgsConstructor;
import lombok.Getter;

/** Một dòng của bảng outbox_events. */
@Getter
@AllArgsConstructor
public class OutboxMessage {

    private final long id;
    private final String eventId;
    private final String topic;
    private final String key;
    // EventEnvelope dạng JSON, đúng nội dung sẽ gửi lên Kafka
    private final String envelope;
    private final int attempts;
}
