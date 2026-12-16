"""
Step 03D.3 — Đặc trưng ngữ cảnh cấp route (cảnh quan, điểm dừng, POI).

Module này ĐỘC LẬP với route_features v2/v3:
    * không sửa FEATURE_NAMES, FeatureConfig hay feature_persistence.py;
    * dùng lại route_loader và geometry_builder để dựng hình học route giống hệt pipeline cũ;
    * ghi vào bảng riêng road_network.route_context_features.

Định nghĩa đặc trưng (theo cấu hình đã chốt):
    green_exposure_ratio       tỷ lệ chiều dài route nằm trong bán kính D quanh mảng xanh
    blue_exposure_ratio        tỷ lệ chiều dài route nằm trong bán kính D quanh mặt nước
    green_blue_exposure_ratio  tỷ lệ chiều dài route nằm trong bán kính D quanh mảng xanh HOẶC mặt nước
    crossings_per_km           số lần route đi qua node có crossing / km
    signals_per_km             số lần route đi qua node có đèn tín hiệu / km
    convenience_within_100m    số cửa hàng tiện lợi (khác nhau) trong bán kính 100 m quanh route

Cách tính tỷ lệ: chia route thành các đoạn sample_step_m (đoạn cuối có thể ngắn hơn),
lấy điểm giữa mỗi đoạn, cộng chiều dài các đoạn có điểm giữa nằm trong vùng đệm D,
chia cho tổng chiều dài. Vì vậy tỷ lệ được trọng số theo chiều dài.
"""
from __future__ import annotations

import hashlib
import json
import math
from dataclasses import asdict, dataclass, replace

from shapely import wkb
from shapely.geometry import LineString, Point
from shapely.ops import unary_union
from shapely.prepared import prep

from .config import FeatureExtractionError

CONTEXT_VERSION = "route_context_v1"
EXPECTED_PROJECTION = "EPSG:32648"   # geometry_builder chọn UTM theo điểm xuất phát; Hà Nội thuộc zone 48N


@dataclass(frozen=True)
class ContextFeatureConfig:
    source_snapshot: str = "bbbike_2026-08-27"
    exposure_radius_m: float = 50.0
    sample_step_m: float = 10.0                     # trùng FeatureConfig.sample_step_m của pipeline cũ
    green_categories: tuple = ("park", "garden", "recreation_ground", "nature_reserve", "forest", "wood")
    blue_categories: tuple = ("water", "reservoir", "riverbank", "river", "canal", "stream")
    excluded_access: tuple = ("private", "no")
    excluded_water_types: tuple = ("wastewater",)   # natural=water + water=wastewater là bể xử lý nước thải
    min_area_m2: float = 0.0                        # đã chốt: không dùng ngưỡng diện tích
    convenience_radius_m: float = 100.0
    crossing_category: str = "crossing"
    signal_category: str = "traffic_signals"
    convenience_category: str = "convenience"

    def __post_init__(self):
        for name in ("exposure_radius_m", "sample_step_m", "convenience_radius_m"):
            v = getattr(self, name)
            if not math.isfinite(v) or v <= 0:
                raise ValueError(f"{name} phải là số dương")
        if self.min_area_m2 < 0:
            raise ValueError("min_area_m2 không được âm")
        if set(self.green_categories) & set(self.blue_categories):
            raise ValueError("Một category không được thuộc cả green và blue")


# Cấu hình chính và các biến thể cho phân tích độ nhạy.
# Mỗi biến thể ghi với context_version riêng để không bao giờ lẫn với bản chính.
VARIANTS: dict[str, tuple[str, ContextFeatureConfig]] = {
    "main":       (CONTEXT_VERSION,                    ContextFeatureConfig()),
    "d25":        (CONTEXT_VERSION + "_sens_d25",      ContextFeatureConfig(exposure_radius_m=25.0)),
    "d100":       (CONTEXT_VERSION + "_sens_d100",     ContextFeatureConfig(exposure_radius_m=100.0)),
    "with_grass": (CONTEXT_VERSION + "_sens_grass",    ContextFeatureConfig(
        green_categories=ContextFeatureConfig().green_categories + ("grass", "grassland"))),
}


def context_config_snapshot(config: ContextFeatureConfig) -> dict:
    return asdict(config)


def context_config_hash(config: ContextFeatureConfig) -> str:
    payload = json.dumps(context_config_snapshot(config), sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()


# ---------------------------------------------------------------------------
# Nạp lớp ngữ cảnh từ DB (một lần cho mọi route)
# ---------------------------------------------------------------------------
@dataclass
class ContextLayers:
    green_zone: object            # PreparedGeometry: vùng đệm D quanh mảng xanh
    blue_zone: object             # mặt nước: hồ/ao (polygon) + sông/kênh (đường)
    any_zone: object
    blue_polygon_zone: object     # chỉ hồ/ao/bể chứa (để chẩn đoán)
    blue_line_zone: object        # chỉ sông/kênh/suối (để chẩn đoán)
    crossing_nodes: frozenset
    signal_nodes: frozenset
    convenience_points: list      # list[Point] trong EPSG:32648
    mapping_hashes: list
    counts: dict


_GEOM_FILTER = {
    "any": "",
    "polygon": "AND GeometryType(geom) IN ('POLYGON', 'MULTIPOLYGON')",
    "line": "AND GeometryType(geom) IN ('LINESTRING', 'MULTILINESTRING')",
}


def _load_area_union(cursor, categories, config, geom_kind="any"):
    if not categories:
        return None, 0
    cursor.execute(
        f"""
        SELECT ST_AsBinary(ST_Transform(geom, 32648))
        FROM road_network.osm_context_areas
        WHERE source_snapshot = %s
          AND category = ANY(%s)
          AND (access IS NULL OR NOT (access = ANY(%s)))
          AND COALESCE(tags->>'water', '') <> ALL(%s)
          AND (area_m2 IS NULL OR area_m2 >= %s)
          {_GEOM_FILTER[geom_kind]}
        """,
        (config.source_snapshot, list(categories), list(config.excluded_access),
         list(config.excluded_water_types), config.min_area_m2),
    )
    geoms = [wkb.loads(bytes(row[0])) for row in cursor.fetchall()]
    geoms = [g for g in geoms if g is not None and not g.is_empty]
    if not geoms:
        return None, 0
    return unary_union(geoms), len(geoms)


def load_context_layers(cursor, config: ContextFeatureConfig) -> ContextLayers:
    cursor.execute(
        """
        SELECT DISTINCT mapping_hash FROM road_network.osm_context_areas WHERE source_snapshot = %s
        UNION
        SELECT DISTINCT mapping_hash FROM road_network.osm_context_points WHERE source_snapshot = %s
        """,
        (config.source_snapshot, config.source_snapshot),
    )
    mapping_hashes = sorted(r[0] for r in cursor.fetchall())
    if len(mapping_hashes) != 1:
        raise FeatureExtractionError(
            f"Snapshot {config.source_snapshot} phải có đúng 1 mapping_hash, đang có {len(mapping_hashes)}. "
            "Kiểm tra lại Step 03D.2."
        )

    green, n_green = _load_area_union(cursor, config.green_categories, config)
    blue_poly, n_blue_poly = _load_area_union(cursor, config.blue_categories, config, "polygon")
    blue_line, n_blue_line = _load_area_union(cursor, config.blue_categories, config, "line")
    if green is None or (blue_poly is None and blue_line is None):
        raise FeatureExtractionError("Không nạp được lớp mảng xanh hoặc mặt nước; kiểm tra Step 03D.2.")

    d = config.exposure_radius_m
    green_buf = green.buffer(d)
    blue_poly_buf = blue_poly.buffer(d) if blue_poly is not None else None
    blue_line_buf = blue_line.buffer(d) if blue_line is not None else None
    blue_buf = unary_union([g for g in (blue_poly_buf, blue_line_buf) if g is not None])
    any_buf = unary_union([green_buf, blue_buf])
    n_blue = n_blue_poly + n_blue_line

    cursor.execute(
        """
        SELECT category, snapped_node_id
        FROM road_network.osm_context_points
        WHERE source_snapshot = %s AND category = ANY(%s) AND snapped_node_id IS NOT NULL
        """,
        (config.source_snapshot, [config.crossing_category, config.signal_category]),
    )
    crossing, signal = set(), set()
    for category, node_id in cursor.fetchall():
        (crossing if category == config.crossing_category else signal).add(int(node_id))

    cursor.execute(
        """
        SELECT ST_AsBinary(ST_Transform(geom, 32648))
        FROM road_network.osm_context_points
        WHERE source_snapshot = %s AND category = %s
        """,
        (config.source_snapshot, config.convenience_category),
    )
    convenience = [wkb.loads(bytes(r[0])) for r in cursor.fetchall()]

    return ContextLayers(
        green_zone=prep(green_buf), blue_zone=prep(blue_buf), any_zone=prep(any_buf),
        blue_polygon_zone=prep(blue_poly_buf) if blue_poly_buf is not None else None,
        blue_line_zone=prep(blue_line_buf) if blue_line_buf is not None else None,
        crossing_nodes=frozenset(crossing), signal_nodes=frozenset(signal),
        convenience_points=convenience, mapping_hashes=mapping_hashes,
        counts={"green_areas": n_green, "blue_areas": n_blue, "blue_polygons": n_blue_poly,
                "blue_lines": n_blue_line, "crossing_nodes": len(crossing),
                "signal_nodes": len(signal), "convenience_points": len(convenience)},
    )


# ---------------------------------------------------------------------------
# Tính đặc trưng cho một route
# ---------------------------------------------------------------------------
def _length_weighted_samples(line: LineString, step: float):
    """Điểm giữa của từng đoạn dài `step` dọc route, kèm chiều dài đoạn (trọng số)."""
    total = line.length
    if not math.isfinite(total) or total <= 0:
        raise FeatureExtractionError("Route line có chiều dài không hợp lệ")
    n = int(math.ceil(total / step))
    out = []
    for i in range(n):
        a, b = i * step, min(total, (i + 1) * step)
        if b > a:
            out.append((line.interpolate((a + b) / 2.0), b - a))
    return out, total


def _ratio(samples, total, zone) -> float:
    if zone is None:
        return 0.0
    inside = sum(w for pt, w in samples if zone.intersects(pt))
    return min(1.0, max(0.0, inside / total))


def compute_context_features(route, geometry: dict, layers: ContextLayers,
                             config: ContextFeatureConfig) -> tuple[dict, dict]:
    """
    route    : RouteData từ feature_extraction.route_loader
    geometry : kết quả build_ordered_geometry (route_line ở hệ mét)
    Trả về (features, diagnostics).
    """
    if geometry.get("projection") != EXPECTED_PROJECTION:
        raise FeatureExtractionError(
            f"Route {route.route_id} được chiếu sang {geometry.get('projection')}, "
            f"khác {EXPECTED_PROJECTION} của lớp ngữ cảnh"
        )
    line: LineString = geometry["route_line"]
    samples, total = _length_weighted_samples(line, config.sample_step_m)

    green = _ratio(samples, total, layers.green_zone)
    blue = _ratio(samples, total, layers.blue_zone)
    any_ = _ratio(samples, total, layers.any_zone)

    # Route khép kín: node cuối trùng node đầu, chỉ đếm một lần.
    # route-service: tuyến thẳng OW1 (không khép kín) giữ node cuối; tuyến vòng tính như bản của nhóm.
    closed = route.node_ids[0] == route.node_ids[-1]
    traversed = route.node_ids[:-1] if closed else route.node_ids
    crossings = sum(1 for n in traversed if n in layers.crossing_nodes)
    signals = sum(1 for n in traversed if n in layers.signal_nodes)
    km = route.route_length_m / 1000.0

    conv_zone = prep(line.buffer(config.convenience_radius_m))
    convenience = sum(1 for p in layers.convenience_points if conv_zone.intersects(p))

    features = {
        "green_blue_exposure_ratio": round(any_, 6),
        "green_exposure_ratio": round(green, 6),
        "blue_exposure_ratio": round(blue, 6),
        "crossings_per_km": round(crossings / km, 6),
        "signals_per_km": round(signals / km, 6),
        "convenience_within_100m": int(convenience),
    }
    diagnostics = {
        "n_samples": len(samples),
        "sampled_length_m": round(total, 3),
        "route_length_m": round(route.route_length_m, 3),
        "blue_polygon_ratio": round(_ratio(samples, total, layers.blue_polygon_zone), 6),
        "blue_line_ratio": round(_ratio(samples, total, layers.blue_line_zone), 6),
        "crossings_count": crossings,
        "signals_count": signals,
        "projection": geometry.get("projection"),
    }
    return features, diagnostics
