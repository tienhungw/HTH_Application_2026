-- Bảng của route-service (gợi ý cho người dùng). Không sửa bảng road_network của nhóm.
CREATE SCHEMA IF NOT EXISTS route_app;

CREATE TABLE route_app.suggestions (
    request_id         UUID PRIMARY KEY REFERENCES road_network.route_requests(request_id) ON DELETE CASCADE,
    user_id            UUID         NOT NULL,
    route_type         VARCHAR(10)  NOT NULL CHECK (route_type IN ('LOOP', 'ONE_WAY')),
    goal_type          VARCHAR(10)  NOT NULL CHECK (goal_type IN ('DISTANCE', 'CALORIES')),
    goal_value         NUMERIC(8,2) NOT NULL CHECK (goal_value > 0),
    target_distance_m  NUMERIC(9,1) NOT NULL CHECK (target_distance_m BETWEEN 1000 AND 30000),
    weight_kg          NUMERIC(4,1),
    assumed_speed_kmh  NUMERIC(4,1),
    origin_lat         DOUBLE PRECISION NOT NULL CHECK (origin_lat BETWEEN -90 AND 90),
    origin_lng         DOUBLE PRECISION NOT NULL CHECK (origin_lng BETWEEN -180 AND 180),
    weather            JSONB        NOT NULL,
    scoring_mode       VARCHAR(10)  NOT NULL DEFAULT 'RULE' CHECK (scoring_mode IN ('RULE', 'MODEL', 'BLEND')),
    model_version      VARCHAR(40),
    elapsed_ms         INT          NOT NULL,
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_suggestions_calorie_weight CHECK (goal_type <> 'CALORIES' OR weight_kg IS NOT NULL)
);
CREATE INDEX ix_suggestions_user ON route_app.suggestions (user_id, created_at DESC);

CREATE TABLE route_app.suggested_routes (
    request_id       UUID         NOT NULL REFERENCES route_app.suggestions(request_id) ON DELETE CASCADE,
    route_id         UUID         NOT NULL REFERENCES road_network.generated_routes(route_id) ON DELETE CASCADE,
    rank             SMALLINT     NOT NULL CHECK (rank BETWEEN 1 AND 20),
    shown            BOOLEAN      NOT NULL,   -- true với 5 tuyến trả về app
    rule_score       DOUBLE PRECISION NOT NULL,
    model_score      DOUBLE PRECISION,
    final_score      DOUBLE PRECISION NOT NULL,
    score_breakdown  JSONB        NOT NULL,
    PRIMARY KEY (request_id, route_id),
    CONSTRAINT ux_suggested_rank UNIQUE (request_id, rank)
);
-- API 3, 5: tra một tuyến theo route_id
CREATE INDEX ix_suggested_routes_route ON route_app.suggested_routes (route_id);

CREATE TABLE route_app.route_selections (
    run_id       UUID PRIMARY KEY,
    route_id     UUID        NOT NULL REFERENCES road_network.generated_routes(route_id),
    request_id   UUID        NOT NULL REFERENCES route_app.suggestions(request_id),
    user_id      UUID        NOT NULL,
    selected_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ix_route_selections_route ON route_app.route_selections (route_id);
