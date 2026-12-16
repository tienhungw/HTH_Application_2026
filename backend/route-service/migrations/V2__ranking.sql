-- 7D: xếp hạng tuyến bằng XGBoost, phản hồi thật từ Running, lịch sử huấn luyện
CREATE TABLE route_app.route_extra_features (
    route_id        UUID PRIMARY KEY REFERENCES road_network.generated_routes(route_id) ON DELETE CASCADE,
    lit_yes_ratio   DOUBLE PRECISION NOT NULL CHECK (lit_yes_ratio BETWEEN 0 AND 1),
    lit_known_ratio DOUBLE PRECISION NOT NULL CHECK (lit_known_ratio BETWEEN 0 AND 1),
    unpaved_ratio   DOUBLE PRECISION NOT NULL CHECK (unpaved_ratio BETWEEN 0 AND 1),
    computed_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE route_app.route_feedback (
    run_id            UUID PRIMARY KEY,
    route_id          UUID         NOT NULL REFERENCES road_network.generated_routes(route_id),
    request_id        UUID         NOT NULL REFERENCES route_app.suggestions(request_id),
    user_id           UUID         NOT NULL,
    rating            SMALLINT     NOT NULL CHECK (rating BETWEEN 1 AND 5),
    tags              TEXT[]       NOT NULL DEFAULT '{}',
    completion_ratio  NUMERIC(5,4) NOT NULL CHECK (completion_ratio BETWEEN 0 AND 1),
    counted           BOOLEAN      NOT NULL,
    distance_m        BIGINT       NOT NULL CHECK (distance_m >= 0),
    rated_at          TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX ix_feedback_route ON route_app.route_feedback (route_id);

CREATE TABLE route_app.ranking_models (
    version              VARCHAR(40) PRIMARY KEY,
    status               VARCHAR(10) NOT NULL CHECK (status IN ('ACTIVE', 'RETIRED', 'REJECTED')),
    feature_names        JSONB       NOT NULL,
    params               JSONB       NOT NULL,
    metrics              JSONB       NOT NULL,   -- ndcg5_model, ndcg5_rule, eval_set, ...
    pseudo_groups        INT         NOT NULL,
    real_groups          INT         NOT NULL,
    artifact_path        VARCHAR(255) NOT NULL,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    activated_at         TIMESTAMPTZ
);
-- Tối đa một mô hình đang dùng
CREATE UNIQUE INDEX ux_ranking_models_active ON route_app.ranking_models ((status)) WHERE status = 'ACTIVE';

CREATE TABLE route_app.training_runs (
    id             UUID PRIMARY KEY,
    trigger        VARCHAR(10) NOT NULL CHECK (trigger IN ('SCHEDULE', 'MANUAL')),
    status         VARCHAR(10) NOT NULL CHECK (status IN ('RUNNING', 'PROMOTED', 'REJECTED', 'SKIPPED', 'FAILED')),
    model_version  VARCHAR(40) REFERENCES route_app.ranking_models(version),
    message        VARCHAR(1000),
    started_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at    TIMESTAMPTZ
);

CREATE TABLE route_app.processed_events (
    event_id VARCHAR(64) PRIMARY KEY, topic VARCHAR(100) NOT NULL, processed_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
