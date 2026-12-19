ALTER TABLE runs
    ADD COLUMN has_heart_condition  BOOLEAN  NOT NULL DEFAULT FALSE,
    ADD COLUMN hr_alert_threshold   SMALLINT NOT NULL DEFAULT 170 CHECK (hr_alert_threshold BETWEEN 100 AND 220);

CREATE TABLE run_heart_rate_alerts (
    id               UUID PRIMARY KEY,
    run_id           UUID        NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
    user_id          UUID        NOT NULL,
    attempt          SMALLINT    NOT NULL CHECK (attempt BETWEEN 1 AND 20),  -- lần thứ mấy liên tục
    heart_rate       SMALLINT    NOT NULL,
    threshold        SMALLINT    NOT NULL,
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    started_at       TIMESTAMPTZ NOT NULL,
    deadline_at      TIMESTAMPTZ NOT NULL,
    ended_at         TIMESTAMPTZ,
    outcome          VARCHAR(15),
    CONSTRAINT ck_hr_alerts_outcome CHECK (outcome IS NULL OR outcome IN ('ACKNOWLEDGED', 'MISSED', 'RUN_ENDED')),
    CONSTRAINT ck_hr_alerts_ended CHECK ((outcome IS NULL) = (ended_at IS NULL)),
    CONSTRAINT ck_hr_alerts_deadline CHECK (deadline_at > started_at)
);
-- Mỗi buổi chạy tối đa một cảnh báo đang mở
CREATE UNIQUE INDEX ux_hr_alerts_open ON run_heart_rate_alerts (run_id) WHERE outcome IS NULL;
CREATE INDEX ix_hr_alerts_run ON run_heart_rate_alerts (run_id, started_at);

CREATE TABLE sos_requests (
    id            UUID PRIMARY KEY,              -- chính là sosId gửi sang Social
    user_id       UUID        NOT NULL,
    run_id        UUID        REFERENCES runs(id) ON DELETE SET NULL,
    source        VARCHAR(25) NOT NULL CHECK (source IN ('MANUAL', 'AUTO_HEART_RATE')),
    latitude      DOUBLE PRECISION,
    longitude     DOUBLE PRECISION,
    location_source VARCHAR(10) NOT NULL CHECK (location_source IN ('DEVICE', 'PHONE', 'NONE')),
    note          VARCHAR(200),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_sos_coords CHECK ((latitude IS NULL) = (longitude IS NULL))
);
CREATE INDEX ix_sos_user ON sos_requests (user_id, created_at DESC);

CREATE TABLE run_ratings (
    run_id      UUID PRIMARY KEY REFERENCES runs(id) ON DELETE CASCADE,
    user_id     UUID         NOT NULL,
    rating      SMALLINT     NOT NULL CHECK (rating BETWEEN 1 AND 5),
    tags        VARCHAR(20)[] NOT NULL DEFAULT '{}',
    comment     VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_ratings_tags CHECK (cardinality(tags) <= 5)
);
