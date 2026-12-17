package DoAn2026.Common.Event;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Duration;
import java.util.List;

/**
 * Đọc/ghi bảng outbox_events. Dùng JdbcTemplate thay vì entity JPA: entity trong common-lib sẽ bị mọi service quét và
 * kiểm tra schema (ddl-auto: validate), kể cả service không bật outbox. JdbcTemplate vẫn chung transaction với JPA.
 */
@RequiredArgsConstructor
public class OutboxStore {

    // Khóa riêng trong từng database: mỗi lúc chỉ một tiến trình gửi, để giữ đúng thứ tự event
    private static final long RELAY_LOCK = 20_260_001L;

    private final JdbcTemplate jdbc;

    public void insert(String eventId, String topic, String key, String envelope) {
        jdbc.update("INSERT INTO outbox_events (event_id, topic, event_key, envelope) VALUES (?, ?, ?, ?)",
                eventId, topic, key, envelope);
    }

    /** Khóa tự nhả khi transaction kết thúc, kể cả khi tiến trình bị tắt đột ngột. */
    public boolean tryLock() {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?)", Boolean.class, RELAY_LOCK));
    }

    /**
     * Event tới hạn gửi, cũ trước. Bỏ qua event có event cũ hơn cùng key đang chờ thử lại, nếu không event mới
     * (vd. mở khóa tài khoản) sẽ vượt lên trước event cũ (khóa tài khoản).
     */
    public List<OutboxMessage> findDue(int limit) {
        return jdbc.query("""
                SELECT o.id, o.event_id, o.topic, o.event_key, o.envelope, o.attempts
                FROM outbox_events o
                WHERE o.next_attempt_at <= clock_timestamp()
                  AND NOT EXISTS (SELECT 1 FROM outbox_events p
                                  WHERE p.event_key = o.event_key AND p.id < o.id
                                    AND p.next_attempt_at > clock_timestamp())
                ORDER BY o.id
                LIMIT ?
                """, (rs, i) -> new OutboxMessage(rs.getLong("id"), rs.getString("event_id"), rs.getString("topic"),
                rs.getString("event_key"), rs.getString("envelope"), rs.getInt("attempts")), limit);
    }

    public void delete(long id) {
        jdbc.update("DELETE FROM outbox_events WHERE id = ?", id);
    }

    public void retryLater(long id, Duration delay) {
        jdbc.update("""
                UPDATE outbox_events
                SET attempts = attempts + 1, next_attempt_at = clock_timestamp() + ? * INTERVAL '1 millisecond'
                WHERE id = ?
                """, delay.toMillis(), id);
    }
}
