-- Transactional Outbox: event ghi cùng transaction với dữ liệu nghiệp vụ, OutboxRelay (common-lib) gửi lên Kafka rồi
-- xóa dòng. Bình thường bảng gần như trống; còn dòng nghĩa là Kafka đang lỗi, event sẽ được gửi lại.
CREATE TABLE outbox_events (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id         VARCHAR(64)  NOT NULL UNIQUE,
    topic            VARCHAR(100) NOT NULL,
    event_key        VARCHAR(100) NOT NULL,
    envelope         TEXT         NOT NULL,
    attempts         INT          NOT NULL DEFAULT 0,
    next_attempt_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- Tìm event cũ hơn cùng key còn chờ gửi (giữ thứ tự theo key)
CREATE INDEX idx_outbox_events_key ON outbox_events (event_key, id);
