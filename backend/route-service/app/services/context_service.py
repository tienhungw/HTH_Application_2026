"""Đặc trưng ngữ cảnh route_context_v1 (mảng xanh/mặt nước, điểm sang đường...) cho mỗi tuyến vừa sinh.

Như survey_app/pipeline.py của nhóm: dựng hình học bằng feature_extraction.geometry_builder (giống route_features_v3),
tính bằng context_features.compute_context_features, ghi road_network.route_context_features. Lớp ngữ cảnh (union
hình học từ osm_context_*) nạp một lần lúc khởi động. Chưa nạp dữ liệu OSM thì `available = False`: tuyến không có
đặc trưng ngữ cảnh và bộ xếp hạng chấm Fuzzy với giá trị thiếu là trung lập.
"""
import json
import logging

from feature_extraction.config import FEATURE_VERSION, FeatureConfig, FeatureExtractionError, config_hash
from feature_extraction.context_features import (VARIANTS, compute_context_features, context_config_hash,
                                                 context_config_snapshot, load_context_layers)
from feature_extraction.geometry_builder import build_ordered_geometry
from feature_extraction.route_loader import GraphCache, load_graph_batch, load_routes_batch

log = logging.getLogger(__name__)

# Phiên bản đã đóng băng mà dữ liệu huấn luyện core_B dùng (survey_app/pipeline.py, feedback_manifest.json)
V3_HASH = "c8e9e6af52de0f74633f131677ef3e0f2824466a4ac494e7488f8df2d2ebc917"
CTX_VERSION, CTX_CFG = VARIANTS["main"]
CTX_HASH = "a8095250b79e068e852edc0c900a15d3d6a6babac1a2dab6c1ae291fe193ceb6"
CONTEXT_COLUMNS = ("green_blue_exposure_ratio", "green_exposure_ratio", "blue_exposure_ratio", "crossings_per_km",
                   "signals_per_km", "convenience_within_100m")

INSERT_SQL = """INSERT INTO road_network.route_context_features
    (route_id, context_version, config_hash, green_blue_exposure_ratio, green_exposure_ratio, blue_exposure_ratio,
     crossings_per_km, signals_per_km, convenience_within_100m, source_snapshot, extraction_config, diagnostics)
    VALUES (%s::uuid, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s::jsonb, %s::jsonb)
    ON CONFLICT (route_id, context_version, config_hash) DO NOTHING"""


def check_frozen_versions() -> None:
    """Dừng nếu pipeline đặc trưng không còn trùng phiên bản đã đóng băng (mô hình sẽ nhận đầu vào khác)."""
    if FEATURE_VERSION != "route_features_v3" or config_hash(FeatureConfig()) != V3_HASH:
        raise RuntimeError("feature_extraction không còn khớp route_features_v3 đã đóng băng")
    if CTX_VERSION != "route_context_v1" or context_config_hash(CTX_CFG) != CTX_HASH:
        raise RuntimeError("context_features không còn khớp route_context_v1 đã đóng băng")


class ContextFeatureService:
    def __init__(self):
        self.layers = None
        self.extraction_config: dict | None = None

    @property
    def available(self) -> bool:
        return self.layers is not None

    def load(self, conn) -> bool:
        try:
            with conn.cursor() as cur:
                self.layers = load_context_layers(cur, CTX_CFG)
        except FeatureExtractionError as exc:
            conn.rollback()
            log.warning("OSM context layers unavailable (%s): context features will be missing", exc)
            self.layers = None
            return False
        conn.commit()
        geom = FeatureConfig()
        self.extraction_config = {**context_config_snapshot(CTX_CFG), "variant": "main",
                                  "mapping_hash": self.layers.mapping_hashes[0],
                                  "geometry_config": {"sample_from": "feature_extraction.FeatureConfig",
                                                      "endpoint_tolerance_m": geom.endpoint_tolerance_m,
                                                      "closure_tolerance_m": geom.closure_tolerance_m}}
        log.info("OSM context layers loaded: %s", self.layers.counts)
        return True

    def extract(self, conn, route_ids: list[str], cache: GraphCache, closed: bool) -> dict[str, dict]:
        """Tính và ghi đặc trưng ngữ cảnh; tuyến lỗi bị bỏ (thiếu đặc trưng), không làm hỏng cả lần gợi ý."""
        if not self.available or not route_ids:
            return {}
        geom_cfg = FeatureConfig()
        out = {}
        with conn.cursor() as cur:
            routes = load_routes_batch(cur, route_ids=route_ids, require_closed=closed)
            shared = load_graph_batch(cur, routes, cache=cache)
            rows = []
            for route in routes:
                try:
                    geometry = build_ordered_geometry(
                        node_ids=route.node_ids, edge_ids=route.edge_ids, road_ids=route.road_ids,
                        nodes=shared.nodes, edge_records=shared.edges, route_length_m=route.route_length_m,
                        config=geom_cfg, require_closed=closed)
                    features, diag = compute_context_features(route, geometry, self.layers, CTX_CFG)
                except FeatureExtractionError as exc:
                    log.warning("Context features failed for route %s: %s", route.route_id, exc)
                    continue
                diag["sampled_vs_route_length_ratio"] = round(diag["sampled_length_m"] / route.route_length_m, 4)
                out[str(route.route_id)] = features
                rows.append((str(route.route_id), CTX_VERSION, CTX_HASH, *(features[c] for c in CONTEXT_COLUMNS),
                             CTX_CFG.source_snapshot, json.dumps(self.extraction_config), json.dumps(diag)))
            if rows:
                cur.executemany(INSERT_SQL, rows)
        conn.commit()
        return out
