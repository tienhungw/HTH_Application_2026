-- Bản final của nhóm (RunningRouteSystem): sinh tuyến v28, đặc trưng v3 + ngữ cảnh OSM v1, xếp hạng core_B
-- (Fuzzy + XGBoost đã đóng băng). Thay tầng 7D cũ (điểm luật + mô hình tự huấn luyện mỗi đêm).

-- ---------------------------------------------------------------------------------------------------------
-- 1. Nguồn request (protocol 03c.3e, sql/survey_04_route_source_migrate.sql của nhóm) + nguồn APP của app
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE road_network.route_requests
    ADD COLUMN IF NOT EXISTS request_source VARCHAR(12) NOT NULL DEFAULT 'SYNTHETIC';
ALTER TABLE road_network.route_requests DROP CONSTRAINT IF EXISTS ck_route_requests_source;
ALTER TABLE road_network.route_requests
    ADD CONSTRAINT ck_route_requests_source CHECK (request_source IN ('SYNTHETIC', 'SURVEY', 'MANUAL', 'APP'));
CREATE INDEX IF NOT EXISTS ix_route_requests_source ON road_network.route_requests (request_source);
-- Request đã tạo từ app trước bản này
UPDATE road_network.route_requests rr SET request_source = 'APP'
WHERE EXISTS (SELECT 1 FROM route_app.suggestions s WHERE s.request_id = rr.request_id);

-- ---------------------------------------------------------------------------------------------------------
-- 2. Ngữ cảnh OSM (sql/step03d1_01_create_tables.sql của nhóm, giữ nguyên cột và ràng buộc)
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS road_network.osm_context_points (
    feature_id      BIGSERIAL PRIMARY KEY,
    osm_type        CHAR(1)  NOT NULL CHECK (osm_type IN ('n', 'w')),
    osm_id          BIGINT   NOT NULL,
    category        TEXT     NOT NULL,
    subtype         TEXT,
    name            TEXT,
    tags            JSONB    NOT NULL,
    snapped_node_id BIGINT,
    snap_distance_m DOUBLE PRECISION CHECK (snap_distance_m IS NULL OR snap_distance_m >= 0),
    geom            geometry(Point, 4326) NOT NULL,
    source_snapshot TEXT     NOT NULL,
    mapping_hash    CHAR(64) NOT NULL,
    imported_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_osm_context_points UNIQUE (osm_type, osm_id, category, source_snapshot)
);
CREATE INDEX IF NOT EXISTS ix_osm_context_points_geom ON road_network.osm_context_points USING GIST (geom);
CREATE INDEX IF NOT EXISTS ix_osm_context_points_cat_node
    ON road_network.osm_context_points (category, snapped_node_id);

CREATE TABLE IF NOT EXISTS road_network.osm_context_areas (
    feature_id      BIGSERIAL PRIMARY KEY,
    osm_type        CHAR(1)  NOT NULL CHECK (osm_type IN ('w', 'r')),
    osm_id          BIGINT   NOT NULL,
    category        TEXT     NOT NULL,
    context_class   TEXT     NOT NULL CHECK (context_class IN ('green', 'blue')),
    access          TEXT,
    name            TEXT,
    area_m2         DOUBLE PRECISION CHECK (area_m2 IS NULL OR area_m2 >= 0),
    tags            JSONB    NOT NULL,
    geom            geometry(Geometry, 4326) NOT NULL,
    source_snapshot TEXT     NOT NULL,
    mapping_hash    CHAR(64) NOT NULL,
    imported_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_osm_context_areas UNIQUE (osm_type, osm_id, category, source_snapshot),
    CONSTRAINT ck_osm_context_areas_geomtype CHECK (
        GeometryType(geom) IN ('POLYGON', 'MULTIPOLYGON', 'LINESTRING', 'MULTILINESTRING'))
);
CREATE INDEX IF NOT EXISTS ix_osm_context_areas_geom ON road_network.osm_context_areas USING GIST (geom);
CREATE INDEX IF NOT EXISTS ix_osm_context_areas_class ON road_network.osm_context_areas (context_class);

CREATE TABLE IF NOT EXISTS road_network.route_context_features (
    route_id                  UUID NOT NULL REFERENCES road_network.generated_routes(route_id) ON DELETE CASCADE,
    context_version           VARCHAR(80) NOT NULL,
    config_hash               CHAR(64)    NOT NULL,
    green_blue_exposure_ratio DOUBLE PRECISION NOT NULL CHECK (green_blue_exposure_ratio BETWEEN 0 AND 1),
    green_exposure_ratio      DOUBLE PRECISION NOT NULL CHECK (green_exposure_ratio BETWEEN 0 AND 1),
    blue_exposure_ratio       DOUBLE PRECISION NOT NULL CHECK (blue_exposure_ratio BETWEEN 0 AND 1),
    crossings_per_km          DOUBLE PRECISION NOT NULL CHECK (crossings_per_km >= 0),
    signals_per_km            DOUBLE PRECISION NOT NULL CHECK (signals_per_km >= 0),
    convenience_within_100m   INTEGER CHECK (convenience_within_100m IS NULL OR convenience_within_100m >= 0),
    source_snapshot           TEXT  NOT NULL,
    extraction_config         JSONB NOT NULL,
    diagnostics               JSONB NOT NULL DEFAULT '{}'::jsonb,
    extracted_at              TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    PRIMARY KEY (route_id, context_version, config_hash)
);

-- ---------------------------------------------------------------------------------------------------------
-- 3. Ảnh chụp mỗi lần xếp hạng: đủ để huấn luyện lại core_B về sau mà không phải tính lại đặc trưng
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE route_app.suggestions DROP CONSTRAINT IF EXISTS suggestions_scoring_mode_check;
ALTER TABLE route_app.suggestions ADD CONSTRAINT suggestions_scoring_mode_check
    CHECK (scoring_mode IN ('RULE', 'MODEL', 'BLEND', 'FUZZY', 'CORE_B', 'FULL_B'));
ALTER TABLE route_app.suggestions ALTER COLUMN model_version TYPE VARCHAR(80);
-- Sở thích người dùng đưa vào bộ xếp hạng (null = không khai báo)
ALTER TABLE route_app.suggestions ADD COLUMN IF NOT EXISTS preferences JSONB;

ALTER TABLE route_app.suggested_routes ALTER COLUMN rule_score DROP NOT NULL;   -- chỉ còn ở dữ liệu cũ
ALTER TABLE route_app.suggested_routes ADD COLUMN IF NOT EXISTS fuzzy_s DOUBLE PRECISION;
-- 11 cột đầu vào của RouteRanker đúng giá trị lúc xếp hạng (route_* + ix_* + user_*)
ALTER TABLE route_app.suggested_routes ADD COLUMN IF NOT EXISTS ranker_input JSONB;

-- ---------------------------------------------------------------------------------------------------------
-- 4. Phiên bản mô hình xếp hạng và job kiểm tra / huấn luyện lại (thay ranking_models, training_runs)
-- ---------------------------------------------------------------------------------------------------------
DROP TABLE IF EXISTS route_app.training_runs;
DROP TABLE IF EXISTS route_app.ranking_models;
DROP TABLE IF EXISTS route_app.route_extra_features;

CREATE TABLE route_app.ranker_versions (
    version          VARCHAR(80)  PRIMARY KEY,
    status           VARCHAR(10)  NOT NULL CHECK (status IN ('ACTIVE', 'RETIRED', 'REJECTED')),
    source           VARCHAR(10)  NOT NULL CHECK (source IN ('BASELINE', 'RETRAINED')),
    ranker           VARCHAR(10)  NOT NULL,
    -- BASELINE: thư mục trong image (ranking/deploy); RETRAINED: thư mục trong volume mô hình
    artifact_dir     VARCHAR(255) NOT NULL,
    manifest         JSONB        NOT NULL,   -- deployment.json của phiên bản
    metrics          JSONB        NOT NULL DEFAULT '{}'::jsonb,
    trained_on       JSONB        NOT NULL DEFAULT '{}'::jsonb,
    -- Lượt phản hồi thật mới nhất đã dùng (rated_at): mốc đếm "lượt hợp lệ mới" cho lần sau
    feedback_cutoff  TIMESTAMPTZ,
    previous_version VARCHAR(80)  REFERENCES route_app.ranker_versions(version),
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    activated_at     TIMESTAMPTZ
);
CREATE UNIQUE INDEX ux_ranker_versions_active ON route_app.ranker_versions ((status)) WHERE status = 'ACTIVE';

CREATE TABLE route_app.ranker_jobs (
    id              UUID PRIMARY KEY,
    trigger         VARCHAR(10)  NOT NULL CHECK (trigger IN ('SCHEDULE', 'MANUAL')),
    -- SKIPPED: chưa đủ ngưỡng; PROMOTED: đã thay mô hình; REJECTED: mô hình mới kém hơn, giữ bản cũ
    status          VARCHAR(10)  NOT NULL CHECK (status IN ('RUNNING', 'SKIPPED', 'PROMOTED', 'REJECTED', 'FAILED')),
    active_version  VARCHAR(80),
    model_version   VARCHAR(80)  REFERENCES route_app.ranker_versions(version),
    checks          JSONB        NOT NULL DEFAULT '{}'::jsonb,
    metrics         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    message         VARCHAR(1000),
    started_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finished_at     TIMESTAMPTZ
);
CREATE INDEX ix_ranker_jobs_started ON route_app.ranker_jobs (started_at DESC);
