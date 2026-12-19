-- Cảnh báo gian lận đường chạy: CHỈ gắn cờ, vẫn tính thành tích và bảng xếp hạng. Admin/leader CLB xem xét sau.
ALTER TABLE runs ADD COLUMN integrity_status     VARCHAR(20)  NOT NULL DEFAULT 'CLEAN';
ALTER TABLE runs ADD COLUMN suspected_distance_m DOUBLE PRECISION NOT NULL DEFAULT 0;
ALTER TABLE runs ADD COLUMN suspected_ratio      NUMERIC(5,4) NOT NULL DEFAULT 0;
-- Mã lý do đã gắn (phân tách bằng dấu phẩy, không trùng): danh sách lịch sử/admin không phải đọc bảng cờ
ALTER TABLE runs ADD COLUMN integrity_reasons    VARCHAR(200);
ALTER TABLE runs ADD COLUMN reviewed_by          UUID;
ALTER TABLE runs ADD COLUMN reviewed_at          TIMESTAMPTZ;
ALTER TABLE runs ADD COLUMN review_note          VARCHAR(500);
ALTER TABLE runs ADD CONSTRAINT ck_runs_integrity_status
    CHECK (integrity_status IN ('CLEAN', 'SUSPECTED', 'CLEARED', 'CONFIRMED_CHEAT'));
ALTER TABLE runs ADD CONSTRAINT ck_runs_suspected CHECK (suspected_distance_m >= 0 AND suspected_ratio BETWEEN 0 AND 1);
ALTER TABLE runs ADD CONSTRAINT ck_runs_reviewed CHECK ((reviewed_by IS NULL) = (reviewed_at IS NULL));
-- Danh sách admin: buổi bị gắn cờ, mới nhất trước
CREATE INDEX ix_runs_integrity ON runs (integrity_status, started_at DESC) WHERE integrity_status <> 'CLEAN';

-- Mỗi khoảng nghi ngờ một dòng; khoảng liên tiếp cùng lý do được gộp (cập nhật ended_at và số đo)
CREATE TABLE run_integrity_flags (
    id               BIGSERIAL PRIMARY KEY,
    run_id           UUID         NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
    reason           VARCHAR(30)  NOT NULL,
    started_at       TIMESTAMPTZ  NOT NULL,
    ended_at         TIMESTAMPTZ  NOT NULL,
    avg_speed_kmh    DOUBLE PRECISION,
    max_speed_kmh    DOUBLE PRECISION,
    avg_heart_rate   DOUBLE PRECISION,
    distance_m       DOUBLE PRECISION NOT NULL DEFAULT 0,   -- quãng đường đã tính nằm trong khoảng nghi ngờ
    detail           VARCHAR(500),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_flags_reason CHECK (reason IN ('IMPOSSIBLE_TRAVEL', 'SUSTAINED_HIGH_SPEED',
        'SPEED_HEART_RATE_MISMATCH', 'FREQUENT_JUMPS', 'UNREALISTIC_PACE')),
    CONSTRAINT ck_flags_interval CHECK (ended_at >= started_at AND distance_m >= 0)
);
CREATE INDEX ix_flags_run ON run_integrity_flags (run_id, started_at);
CREATE INDEX ix_flags_reason_created ON run_integrity_flags (reason, created_at DESC);
