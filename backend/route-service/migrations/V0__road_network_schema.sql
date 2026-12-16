-- Schema road_network của nhóm (dữ liệu bản đồ Hà Đông – Thanh Xuân và kết quả sinh tuyến).
-- Tên cột, kiểu dữ liệu, khóa suy ra từ các câu SQL trong gen_road/, database/, feature_extraction/,
-- environment_pipeline/import_to_db_v2.py, sql/migrate_route_features_to_columns.sql và các sheet của
-- infra/route-data/road_network_export.xlsx. Dữ liệu nạp bằng scripts/import_road_network.py.
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE SCHEMA IF NOT EXISTS road_network;

-- load_graph.py: highway, foot, access, sidewalk, oneway, ST_AsGeoJSON(r.geom)
CREATE TABLE IF NOT EXISTS road_network.roads (
    road_id                     BIGINT PRIMARY KEY,
    name                        TEXT,
    highway                     TEXT NOT NULL,
    surface                     TEXT,
    maxspeed_kmh                INTEGER,
    estimated_running_speed_kmh DOUBLE PRECISION,
    length_m                    DOUBLE PRECISION,
    estimated_time_sec          DOUBLE PRECISION,
    oneway                      TEXT,
    junction                    TEXT,
    lanes                       TEXT,
    lit                         TEXT,
    sidewalk                    TEXT,
    smoothness                  TEXT,
    incline                     TEXT,
    bridge                      TEXT,
    tunnel                      TEXT,
    access                      TEXT,
    foot                        TEXT,
    geometry_wkt                TEXT,
    geom                        geometry(MultiLineString, 4326) NOT NULL
);

-- load_graph.py: node_id, latitude, longitude, ST_DWithin(geom::geography, ...)
CREATE TABLE IF NOT EXISTS road_network.nodes (
    node_id    BIGINT PRIMARY KEY,
    latitude   DOUBLE PRECISION NOT NULL,
    longitude  DOUBLE PRECISION NOT NULL,
    out_degree INTEGER,
    in_degree  INTEGER,
    degree     INTEGER,
    geom       geometry(Point, 4326) NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_nodes_geom ON road_network.nodes USING GIST (geom);
-- load_subgraph lọc theo geom::geography: index biểu thức để ST_DWithin dùng được index
CREATE INDEX IF NOT EXISTS ix_nodes_geog ON road_network.nodes USING GIST ((geom::geography));

-- route_edges.verify_edges_in_database yêu cầu edge_id duy nhất; route_loader đọc ST_AsGeoJSON(e.geom)
CREATE TABLE IF NOT EXISTS road_network.edges (
    edge_id                     BIGINT PRIMARY KEY,
    road_id                     BIGINT NOT NULL REFERENCES road_network.roads (road_id),
    from_node                   BIGINT NOT NULL REFERENCES road_network.nodes (node_id),
    to_node                     BIGINT NOT NULL REFERENCES road_network.nodes (node_id),
    distance_m                  DOUBLE PRECISION NOT NULL,
    estimated_running_speed_kmh DOUBLE PRECISION,
    travel_time_sec             DOUBLE PRECISION,
    geom                        geometry(LineString, 4326) NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_edges_from_node ON road_network.edges (from_node);
CREATE INDEX IF NOT EXISTS ix_edges_to_node ON road_network.edges (to_node);
CREATE INDEX IF NOT EXISTS ix_edges_road ON road_network.edges (road_id);

-- route_persistence.persist_generation
CREATE TABLE IF NOT EXISTS road_network.route_requests (
    request_id               UUID PRIMARY KEY,
    start_node               BIGINT NOT NULL REFERENCES road_network.nodes (node_id),
    start_point              geometry(Point, 4326) NOT NULL,
    target_distance_m        DOUBLE PRECISION NOT NULL,
    tolerance                DOUBLE PRECISION NOT NULL,
    distance_min_m           DOUBLE PRECISION NOT NULL,
    distance_max_m           DOUBLE PRECISION NOT NULL,
    max_routes_per_algorithm INTEGER NOT NULL,
    requested_algorithms     TEXT[] NOT NULL,
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE IF NOT EXISTS road_network.algorithm_runs (
    run_id            UUID PRIMARY KEY,
    request_id        UUID NOT NULL REFERENCES road_network.route_requests (request_id) ON DELETE CASCADE,
    algorithm         VARCHAR(10) NOT NULL,
    algorithm_version VARCHAR(80),
    status            VARCHAR(20) NOT NULL,
    stop_reason       TEXT,
    routes_count      INTEGER NOT NULL DEFAULT 0,
    elapsed_s         DOUBLE PRECISION,
    counters          JSONB,
    parameters        JSONB,
    error_message     TEXT,
    started_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    finished_at       TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS ix_algorithm_runs_request ON road_network.algorithm_runs (request_id);

CREATE TABLE IF NOT EXISTS road_network.generated_routes (
    route_id           UUID PRIMARY KEY,
    run_id             UUID NOT NULL REFERENCES road_network.algorithm_runs (run_id) ON DELETE CASCADE,
    request_id         UUID NOT NULL REFERENCES road_network.route_requests (request_id) ON DELETE CASCADE,
    route_index        INTEGER NOT NULL,
    distance_m         DOUBLE PRECISION NOT NULL,
    estimated_time_sec DOUBLE PRECISION,
    geom               geometry(LineString, 4326) NOT NULL,
    node_ids           BIGINT[] NOT NULL,
    edge_ids           BIGINT[] NOT NULL,
    road_ids           BIGINT[] NOT NULL,
    route_metadata     JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS ix_generated_routes_request ON road_network.generated_routes (request_id);
CREATE INDEX IF NOT EXISTS ix_generated_routes_run ON road_network.generated_routes (run_id);

-- Theo sql/migrate_route_features_to_columns.sql (dạng cột, không còn cột JSONB features).
-- Khác bản gốc: mean_radius_m, max_radius_m cho phép NULL vì tuyến thẳng (OW1) không có các đặc trưng này.
CREATE TABLE IF NOT EXISTS road_network.route_features (
    route_id                    UUID NOT NULL REFERENCES road_network.generated_routes (route_id) ON DELETE CASCADE,
    feature_version             VARCHAR(80) NOT NULL,
    config_hash                 CHAR(64) NOT NULL,
    extraction_config           JSONB NOT NULL,
    diagnostics                 JSONB NOT NULL DEFAULT '{}'::jsonb,
    extracted_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    route_length_m              DOUBLE PRECISION NOT NULL,
    distance_error_ratio        DOUBLE PRECISION NOT NULL,
    distance_signed_error_ratio DOUBLE PRECISION NOT NULL,
    estimated_time_sec          DOUBLE PRECISION NOT NULL,
    enclosed_area_m2            DOUBLE PRECISION,
    circularity                 DOUBLE PRECISION,
    mean_radius_m               DOUBLE PRECISION,
    max_radius_m                DOUBLE PRECISION,
    turn_density_per_km         DOUBLE PRECISION NOT NULL,
    total_abs_turn_deg          DOUBLE PRECISION NOT NULL,
    intersection_density_per_km DOUBLE PRECISION NOT NULL,
    mean_edge_length_m          DOUBLE PRECISION NOT NULL,
    short_edge_length_ratio     DOUBLE PRECISION NOT NULL,
    dedicated_path_ratio        DOUBLE PRECISION NOT NULL,
    major_road_ratio            DOUBLE PRECISION NOT NULL,
    residential_road_ratio      DOUBLE PRECISION NOT NULL,
    sidewalk_known_ratio        DOUBLE PRECISION NOT NULL,
    PRIMARY KEY (route_id, feature_version, config_hash),
    CONSTRAINT ck_rf_positive_length CHECK (route_length_m > 0),
    CONSTRAINT ck_rf_positive_time CHECK (estimated_time_sec > 0),
    CONSTRAINT ck_rf_ratio_bounds CHECK (
        distance_error_ratio >= 0
        AND short_edge_length_ratio BETWEEN 0 AND 1
        AND dedicated_path_ratio BETWEEN 0 AND 1
        AND major_road_ratio BETWEEN 0 AND 1
        AND residential_road_ratio BETWEEN 0 AND 1
        AND sidewalk_known_ratio BETWEEN 0 AND 1
        AND (circularity IS NULL OR circularity BETWEEN 0 AND 1)
    )
);
CREATE INDEX IF NOT EXISTS ix_route_features_version ON road_network.route_features (feature_version, config_hash);

-- environment_pipeline/import_to_db_v2.py: COLUMNS; các cột đo phải cho phép NULL (check_schema),
-- mỗi giờ một dòng (verify kiểm COUNT(DISTINCT observation_time_utc) = số dòng)
CREATE TABLE IF NOT EXISTS road_network.environmental_observations (
    observation_time_utc  TIMESTAMPTZ PRIMARY KEY,
    city                  TEXT NOT NULL,
    country_code          TEXT NOT NULL,
    timezone              TEXT NOT NULL,
    aqi                   DOUBLE PRECISION,
    co_ug_m3              DOUBLE PRECISION,
    no2_ug_m3             DOUBLE PRECISION,
    o3_ug_m3              DOUBLE PRECISION,
    pm10_ug_m3            DOUBLE PRECISION,
    pm25_ug_m3            DOUBLE PRECISION,
    so2_ug_m3             DOUBLE PRECISION,
    clouds_pct            DOUBLE PRECISION,
    precipitation_mm      DOUBLE PRECISION,
    pressure_hpa          DOUBLE PRECISION,
    relative_humidity_pct DOUBLE PRECISION,
    temperature_c         DOUBLE PRECISION,
    uv_index              DOUBLE PRECISION,
    wind_speed_m_s        DOUBLE PRECISION
);
