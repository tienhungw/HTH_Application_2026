CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE runs (
    id                     UUID PRIMARY KEY,
    user_id                UUID         NOT NULL,
    device_id              UUID         NOT NULL,
    route_id               UUID         NOT NULL,     -- tham chiếu logic tới Route Service
    route_request_id       UUID         NOT NULL,
    route_type             VARCHAR(10)  NOT NULL,
    route_distance_m       INT          NOT NULL,
    route_geom             geometry(LineString, 4326) NOT NULL,  -- bản sao, không phụ thuộc Route xóa dữ liệu
    route_end_lat          DOUBLE PRECISION NOT NULL,
    route_end_lng          DOUBLE PRECISION NOT NULL,
    weight_kg              NUMERIC(4,1) NOT NULL,
    age                    SMALLINT,
    status                 VARCHAR(10)  NOT NULL,
    started_at             TIMESTAMPTZ  NOT NULL,
    last_resumed_at        TIMESTAMPTZ,              -- null khi đang PAUSED hoặc đã kết thúc
    active_duration_ms     BIGINT       NOT NULL DEFAULT 0,  -- tổng thời gian RUNNING đã chốt
    distance_m             DOUBLE PRECISION NOT NULL DEFAULT 0,
    calories               DOUBLE PRECISION NOT NULL DEFAULT 0,
    max_speed_kmh          DOUBLE PRECISION NOT NULL DEFAULT 0,
    heart_rate_sum         BIGINT       NOT NULL DEFAULT 0,
    heart_rate_samples     INT          NOT NULL DEFAULT 0,
    max_heart_rate         SMALLINT,
    last_point_at          TIMESTAMPTZ,
    last_lat               DOUBLE PRECISION,
    last_lng               DOUBLE PRECISION,
    finished_at            TIMESTAMPTZ,
    finish_reason          VARCHAR(20),
    counted                BOOLEAN,
    completion_ratio       NUMERIC(5,4),
    track_geom             geometry(LineString, 4326),
    version                BIGINT       NOT NULL DEFAULT 0,
    created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_runs_status CHECK (status IN ('RUNNING', 'PAUSED', 'FINISHED', 'DISCARDED')),
    CONSTRAINT ck_runs_route_type CHECK (route_type IN ('LOOP', 'ONE_WAY')),
    CONSTRAINT ck_runs_numbers CHECK (distance_m >= 0 AND calories >= 0 AND active_duration_ms >= 0
                                       AND route_distance_m > 0 AND weight_kg BETWEEN 20 AND 300),
    CONSTRAINT ck_runs_resumed CHECK ((status = 'RUNNING') = (last_resumed_at IS NOT NULL)),
    CONSTRAINT ck_runs_finished CHECK ((status = 'FINISHED') = (finished_at IS NOT NULL AND finish_reason IS NOT NULL AND counted IS NOT NULL)),
    CONSTRAINT ck_runs_finish_reason CHECK (finish_reason IS NULL OR finish_reason IN ('MANUAL', 'AUTO_ARRIVED', 'AUTO_ABANDONED', 'ACCOUNT_DELETED'))
);
-- Mỗi người tối đa một buổi đang chạy
CREATE UNIQUE INDEX ux_runs_one_active ON runs (user_id) WHERE status IN ('RUNNING', 'PAUSED');
CREATE INDEX ix_runs_user_history ON runs (user_id, started_at DESC) WHERE status = 'FINISHED';
CREATE INDEX ix_runs_active_watch ON runs (status, last_point_at) WHERE status IN ('RUNNING', 'PAUSED');

CREATE TABLE run_track_points (
    id                 BIGSERIAL PRIMARY KEY,
    run_id             UUID         NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
    segment_index      INT          NOT NULL,       -- tăng mỗi lần tiếp tục chạy
    recorded_at        TIMESTAMPTZ  NOT NULL,
    received_at        TIMESTAMPTZ  NOT NULL,
    latitude           DOUBLE PRECISION,
    longitude          DOUBLE PRECISION,
    heart_rate         SMALLINT,
    accepted           BOOLEAN      NOT NULL,       -- được dùng để tính quãng đường
    reject_reason      VARCHAR(12),
    segment_distance_m DOUBLE PRECISION NOT NULL DEFAULT 0,
    segment_speed_kmh  DOUBLE PRECISION,
    cumulative_m       DOUBLE PRECISION NOT NULL,
    CONSTRAINT ck_points_coords CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT ck_points_reason CHECK (accepted = (reject_reason IS NULL) OR reject_reason = 'GAP_ANCHOR'),
    CONSTRAINT ck_points_hr CHECK (heart_rate IS NULL OR heart_rate BETWEEN 30 AND 250)
);
CREATE INDEX ix_points_run_time ON run_track_points (run_id, recorded_at);

CREATE TABLE run_status_logs (
    id          BIGSERIAL PRIMARY KEY,
    run_id      UUID        NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
    from_status VARCHAR(10),
    to_status   VARCHAR(10) NOT NULL,
    reason      VARCHAR(30),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_status_logs_run ON run_status_logs (run_id, created_at);

CREATE TABLE run_splits (
    run_id            UUID     NOT NULL REFERENCES runs(id) ON DELETE CASCADE,
    km_index          SMALLINT NOT NULL CHECK (km_index >= 1),
    duration_seconds  INT      NOT NULL CHECK (duration_seconds > 0),
    average_heart_rate SMALLINT,
    PRIMARY KEY (run_id, km_index)
);

CREATE TABLE processed_events (
    event_id VARCHAR(64) PRIMARY KEY, topic VARCHAR(100) NOT NULL, processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
