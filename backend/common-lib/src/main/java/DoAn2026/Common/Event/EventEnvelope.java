package DoAn2026.Common.Event;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Vỏ bọc chung của mọi event Kafka. Consumer đọc envelope với payload dạng Map,
 * sau đó gọi {@link #payloadAs(ObjectMapper, Class)} để đổi sang class payload cụ thể.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventEnvelope<T> {

    public static final int CURRENT_VERSION = 1;

    // ID ngẫu nhiên, consumer dùng để chống xử lý trùng
    private String eventId;
    // Bằng tên topic
    private String eventType;
    private int version;
    private LocalDateTime occurredAt;
    private String sourceService;
    private String correlationId;
    private T payload;

    public <P> P payloadAs(ObjectMapper mapper, Class<P> type) {
        return mapper.convertValue(payload, type);
    }
}
