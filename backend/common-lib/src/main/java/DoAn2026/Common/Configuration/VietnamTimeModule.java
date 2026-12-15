package DoAn2026.Common.Configuration;

import DoAn2026.Common.Utils.TimeUtils;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/**
 * JSON cho LocalDateTime (giờ Việt Nam):
 * - Ghi: kèm offset, vd. "2026-11-27T19:30:00+07:00", để client (app di động, Kafka consumer) đọc đúng thời điểm
 *   ở bất kỳ múi giờ nào.
 * - Đọc: nhận "…Z", "…+hh:mm" (đổi về giờ Việt Nam) hoặc không có offset (hiểu là giờ Việt Nam). Số (epoch milli)
 *   cũng được nhận cho tương thích bản tin cũ.
 */
public class VietnamTimeModule extends SimpleModule {

    private static final DateTimeFormatter OUTPUT = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    public VietnamTimeModule() {
        super("VietnamTimeModule");
        addSerializer(LocalDateTime.class, new Serializer());
        addDeserializer(LocalDateTime.class, new Deserializer());
    }

    static final class Serializer extends JsonSerializer<LocalDateTime> {
        @Override
        public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            // Cắt về mili giây như Instant cũ để chuỗi gọn, ổn định giữa các service
            gen.writeString(OUTPUT.format(TimeUtils.toOffset(value.truncatedTo(ChronoUnit.MILLIS))));
        }
    }

    static final class Deserializer extends JsonDeserializer<LocalDateTime> {
        @Override
        public LocalDateTime deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            if (p.currentToken() == JsonToken.VALUE_NUMBER_INT) {
                return TimeUtils.fromEpochMilli(p.getLongValue());
            }
            String text = p.getValueAsString();
            if (text == null || text.isBlank()) {
                return null;
            }
            String s = text.trim();
            try {
                if (hasOffset(s)) {
                    return TimeUtils.fromInstant(OffsetDateTime.parse(s).toInstant());
                }
                return LocalDateTime.parse(s);
            } catch (DateTimeParseException e) {
                return (LocalDateTime) ctxt.handleWeirdStringValue(LocalDateTime.class, s, "Thời gian không hợp lệ");
            }
        }

        // "Z" hoặc "+hh:mm" / "-hh:mm" sau phần giờ (dấu '-' trong phần ngày không tính)
        private static boolean hasOffset(String s) {
            int t = s.indexOf('T');
            if (t < 0) {
                return false;
            }
            String time = s.substring(t);
            return time.endsWith("Z") || time.indexOf('+') > 0 || time.indexOf('-') > 0;
        }
    }
}
