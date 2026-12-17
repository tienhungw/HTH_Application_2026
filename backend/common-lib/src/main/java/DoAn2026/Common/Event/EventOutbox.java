package DoAn2026.Common.Event;

/**
 * Nơi giữ event chờ gửi Kafka (Transactional Outbox). Tách interface để {@link EventPublisher} dùng được ở service
 * không có database. Chỉ có bean khi service đặt {@code app.outbox.enabled=true}.
 */
public interface EventOutbox {

    /** Ghi event vào database, cùng transaction với dữ liệu nghiệp vụ nếu đang có transaction. */
    void save(String topic, String key, EventEnvelope<Object> envelope);

    /** Báo có event mới đã commit để gửi ngay, không chờ lượt quét định kỳ. Không bao giờ ném lỗi. */
    void wakeUp();
}
