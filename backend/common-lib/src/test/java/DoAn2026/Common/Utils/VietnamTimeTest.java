package DoAn2026.Common.Utils;

import DoAn2026.Common.Configuration.VietnamTimeModule;
import DoAn2026.Common.Event.EventEnvelope;
import DoAn2026.Common.Event.Payload.AuthPayloads;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.kafka.support.serializer.JsonSerializer;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Thời gian toàn hệ thống: LocalDateTime giờ Việt Nam, JSON kèm +07:00, đọc được cả dạng cũ "…Z". */
class VietnamTimeTest {

    // Giống ObjectMapper Spring dựng từ CommonWebAutoConfiguration
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .registerModule(new VietnamTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    record Holder(LocalDateTime at) {}

    @Test
    void now_isVietnamTime_whateverTheClockZone() {
        Clock utc = Clock.fixed(Instant.parse("2026-11-27T17:30:00Z"), ZoneOffset.UTC);
        assertThat(TimeUtils.now(utc)).isEqualTo(LocalDateTime.of(2026, 11, 28, 0, 30));
    }

    @Test
    void conversions_roundTrip() {
        LocalDateTime t = LocalDateTime.of(2026, 11, 27, 19, 30, 5, 123_000_000);
        assertThat(TimeUtils.toInstant(t)).isEqualTo(Instant.parse("2026-11-27T12:30:05.123Z"));
        assertThat(TimeUtils.fromEpochMilli(TimeUtils.toEpochMilli(t))).isEqualTo(t);
        assertThat(TimeUtils.fromDate(TimeUtils.toDate(t))).isEqualTo(t);
        assertThat(TimeUtils.parse("2026-11-27T12:30:05.123Z")).isEqualTo(t);
        assertThat(TimeUtils.parse("2026-11-27T19:30:05.123")).isEqualTo(t);
    }

    @Test
    void json_writesOffset() throws Exception {
        String json = mapper.writeValueAsString(new Holder(LocalDateTime.of(2026, 11, 27, 19, 30, 0, 456_789_000)));
        assertThat(json).isEqualTo("{\"at\":\"2026-11-27T19:30:00.456+07:00\"}");
    }

    @Test
    void json_readsOffsetZuluLocalAndEpoch() throws Exception {
        LocalDateTime expected = LocalDateTime.of(2026, 11, 27, 19, 30);
        assertThat(mapper.readValue("{\"at\":\"2026-11-27T19:30:00+07:00\"}", Holder.class).at()).isEqualTo(expected);
        assertThat(mapper.readValue("{\"at\":\"2026-11-27T12:30:00Z\"}", Holder.class).at()).isEqualTo(expected);
        assertThat(mapper.readValue("{\"at\":\"2026-11-27T19:30:00\"}", Holder.class).at()).isEqualTo(expected);
        long epoch = Instant.parse("2026-11-27T12:30:00Z").toEpochMilli();
        assertThat(mapper.readValue("{\"at\":" + epoch + "}", Holder.class).at()).isEqualTo(expected);
    }

    @Test
    void kafka_envelopeRoundTrip_keepsTimes() {
        LocalDateTime occurred = LocalDateTime.of(2026, 11, 27, 19, 30, 1);
        LocalDateTime registered = LocalDateTime.of(2026, 11, 27, 8, 0);
        EventEnvelope<Object> envelope = EventEnvelope.<Object>builder().eventId("e1").eventType("AUTH_ACCOUNT_REGISTERED")
                .version(1).occurredAt(occurred).sourceService("auth-service")
                .payload(AuthPayloads.UserRegisteredPayload.builder().userId("a1").registeredAt(registered).build())
                .build();

        // Như CommonKafkaAutoConfiguration: cả producer và consumer dùng ObjectMapper của Spring
        try (JsonSerializer<Object> serializer = new JsonSerializer<>(mapper);
             @SuppressWarnings("rawtypes") JsonDeserializer<EventEnvelope> deserializer = new JsonDeserializer<>(EventEnvelope.class, mapper, false)) {
            serializer.setAddTypeInfo(false);
            deserializer.addTrustedPackages("DoAn2026.*");
            byte[] bytes = serializer.serialize("t", envelope);
            assertThat(new String(bytes)).contains("\"occurredAt\":\"2026-11-27T19:30:01+07:00\"");

            EventEnvelope<?> read = deserializer.deserialize("t", bytes);
            assertThat(read.getOccurredAt()).isEqualTo(occurred);
            assertThat(((Map<?, ?>) read.getPayload()).get("registeredAt")).isEqualTo("2026-11-27T08:00:00+07:00");
            assertThat(read.payloadAs(mapper, AuthPayloads.UserRegisteredPayload.class).getRegisteredAt()).isEqualTo(registered);
        }
    }
}
