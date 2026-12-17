-- Club Service phần 2/3: sự kiện của CLB, người tham gia, buổi chạy đã được tính

CREATE TABLE club_events (
    id                       UUID PRIMARY KEY,
    club_id                  UUID          NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
    creator_id               UUID          NOT NULL REFERENCES club_users(user_id),
    name                     VARCHAR(150)  NOT NULL,
    description              VARCHAR(2000) NOT NULL,
    cover_url                VARCHAR(500),
    cover_public_id          VARCHAR(255),
    type                     VARCHAR(20)   NOT NULL,
    target_distance_meters   INT,
    start_at                 TIMESTAMPTZ   NOT NULL,
    end_at                   TIMESTAMPTZ   NOT NULL,
    max_participants         INT,
    status                   VARCHAR(20)   NOT NULL,
    participant_count        INT           NOT NULL DEFAULT 0,
    reviewed_by              UUID,
    reviewed_at              TIMESTAMPTZ,
    status_reason            VARCHAR(500),
    published_at             TIMESTAMPTZ,
    version                  BIGINT        NOT NULL DEFAULT 0,
    created_at               TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_events_name CHECK (length(btrim(name)) BETWEEN 5 AND 150),
    CONSTRAINT ck_events_type CHECK (type IN ('DISTANCE_CHALLENGE', 'FASTEST_TIME')),
    CONSTRAINT ck_events_status CHECK (status IN ('PENDING_APPROVAL', 'PUBLISHED', 'REJECTED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT ck_events_window CHECK (end_at > start_at),
    -- FASTEST_TIME bắt buộc có quãng đường mục tiêu; DISTANCE_CHALLENGE thì không
    CONSTRAINT ck_events_target CHECK (
        (type = 'FASTEST_TIME' AND target_distance_meters BETWEEN 1000 AND 100000)
        OR (type = 'DISTANCE_CHALLENGE' AND target_distance_meters IS NULL)),
    CONSTRAINT ck_events_max_participants CHECK (max_participants IS NULL OR max_participants BETWEEN 2 AND 1000),
    CONSTRAINT ck_events_participants CHECK (participant_count >= 0 AND (max_participants IS NULL OR participant_count <= max_participants)),
    CONSTRAINT ck_events_published CHECK ((status = 'PUBLISHED') = (published_at IS NOT NULL) OR status = 'CANCELLED'),
    CONSTRAINT ck_events_reason CHECK (status NOT IN ('REJECTED', 'CANCELLED') OR status_reason IS NOT NULL),
    CONSTRAINT ck_events_cover_pair CHECK ((cover_url IS NULL) = (cover_public_id IS NULL))
);
CREATE INDEX ix_events_club ON club_events (club_id, status, start_at DESC);
CREATE INDEX ix_events_status_window ON club_events (status, start_at, end_at);

CREATE TABLE club_event_participants (
    id                     UUID PRIMARY KEY,
    event_id               UUID        NOT NULL REFERENCES club_events(id) ON DELETE CASCADE,
    user_id                UUID        NOT NULL REFERENCES club_users(user_id),
    joined_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    total_distance_meters  BIGINT      NOT NULL DEFAULT 0,
    total_duration_seconds BIGINT      NOT NULL DEFAULT 0,
    run_count              INT         NOT NULL DEFAULT 0,
    best_time_seconds      INT,
    best_time_run_id       UUID,
    -- Thời điểm đạt thành tích hiện tại: hòa điểm thì ai đạt trước xếp trên
    achieved_at            TIMESTAMPTZ,
    CONSTRAINT ux_event_participants UNIQUE (event_id, user_id),
    CONSTRAINT ck_participants_totals CHECK (total_distance_meters >= 0 AND total_duration_seconds >= 0 AND run_count >= 0),
    CONSTRAINT ck_participants_best CHECK ((best_time_seconds IS NULL) = (best_time_run_id IS NULL)),
    CONSTRAINT ck_participants_best_positive CHECK (best_time_seconds IS NULL OR best_time_seconds > 0)
);
CREATE INDEX ix_participants_user ON club_event_participants (user_id);
CREATE INDEX ix_participants_distance ON club_event_participants (event_id, total_distance_meters DESC, achieved_at);
CREATE INDEX ix_participants_best ON club_event_participants (event_id, best_time_seconds, achieved_at) WHERE best_time_seconds IS NOT NULL;

-- Mỗi buổi chạy chỉ được cộng một lần cho mỗi sự kiện
CREATE TABLE club_event_runs (
    id                UUID PRIMARY KEY,
    event_id          UUID        NOT NULL REFERENCES club_events(id) ON DELETE CASCADE,
    run_id            UUID        NOT NULL,
    user_id           UUID        NOT NULL,
    distance_meters   BIGINT      NOT NULL,
    duration_seconds  BIGINT      NOT NULL,
    estimated_seconds INT,
    started_at        TIMESTAMPTZ NOT NULL,
    ended_at          TIMESTAMPTZ NOT NULL,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_event_runs UNIQUE (event_id, run_id),
    CONSTRAINT ck_event_runs_values CHECK (distance_meters > 0 AND duration_seconds > 0 AND ended_at > started_at)
);
CREATE INDEX ix_event_runs_user ON club_event_runs (event_id, user_id, started_at DESC);
