"""Đặc trưng hình học của route.

Lịch sử phương pháp tính góc rẽ:
    route_features_v2: góc tại điểm nối giữa các edge (_turn_angle_degrees, legacy).
    route_features_v3: góc tại mọi đỉnh của polyline route sau khi đơn giản hóa
                       Douglas–Peucker với dung sai turn_simplify_tolerance_m (_route_turn_angles).

Từ v3, compute_geometry_features() dùng _route_turn_angles() để pipeline chính và
scripts/reextract_turn_features_v3.py tính góc rẽ bằng CÙNG MỘT hàm.
"""
from __future__ import annotations
import math
from shapely.geometry import LineString, Point, Polygon
from .config import FeatureConfig, FeatureExtractionError

TURN_METHOD = "polyline_douglas_peucker"


def _turn_angle_degrees(line_before: LineString, line_after: LineString, arm_m: float) -> float:
    """LEGACY (route_features_v2) — không còn được compute_geometry_features() sử dụng.

    Giữ lại chỉ để tái lập/đối chiếu kết quả v2. Góc giữa cánh tay cuối và đầu của hai edge liền kề.
    """
    b_len, a_len = line_before.length, line_after.length
    b = line_before.interpolate(max(0.0, b_len - min(arm_m, b_len / 2)))
    pivot = line_before.interpolate(b_len)
    a = line_after.interpolate(min(arm_m, a_len / 2))
    vx, vy = pivot.x - b.x, pivot.y - b.y
    wx, wy = a.x - pivot.x, a.y - pivot.y
    denom = math.hypot(vx, vy) * math.hypot(wx, wy)
    if denom < 1e-9:
        return 0.0
    return math.degrees(math.acos(max(-1.0, min(1.0, (vx * wx + vy * wy) / denom))))


def compute_geometry_features(route_line: LineString, metric_lines: list[LineString], start_xy: Point, geom_length: float, route_length_m: float, config: FeatureConfig):
    coords = list(route_line.coords)
    area: float | None = None
    circularity: float | None = None
    area_reason: str | None = None
    if not route_line.is_simple:
        area_reason = "self_intersection_or_overlap"
    else:
        polygon = Polygon(coords)
        if not polygon.is_valid or polygon.is_empty or polygon.area <= 0:
            area_reason = "invalid_or_degenerate_polygon"
        else:
            area = float(polygon.area)
            circularity = 4 * math.pi * area / (geom_length * geom_length)
            if not (0 < circularity <= 1 + 1e-6):
                area_reason = "invalid_circularity"
                area = circularity = None
    if area_reason and not config.allow_invalid_area:
        raise FeatureExtractionError(f"Cannot compute area/circularity: {area_reason}")
    # Equally spaced *arc-length* midpoint samples: robust to vertex density.
    n_samples = max(1, math.ceil(route_line.length / config.sample_step_m))
    radii = [start_xy.distance(route_line.interpolate((j+0.5) * route_line.length/n_samples))
             for j in range(n_samples)]
    mean_radius = sum(radii) / n_samples
    # Exact maximum of Euclidean distance to fixed start over a polyline occurs at a vertex.
    max_radius = max(start_xy.distance(Point(x, y)) for x, y in route_line.coords)
    # v3: góc rẽ trên toàn bộ polyline đã đơn giản hóa (xem _route_turn_angles).
    # metric_lines vẫn được nhận để giữ nguyên chữ ký hàm, nhưng không còn dùng để tính góc.
    angles = _route_turn_angles(route_line, config)
    turns = sum(a >= config.turn_threshold_deg for a in angles)
    return {
        "enclosed_area_m2": area,
        "circularity": circularity,
        "mean_radius_m": float(mean_radius),
        "max_radius_m": float(max_radius),
        "turn_density_per_km": turns / (route_length_m / 1000),
        "total_abs_turn_deg": float(sum(angles)),
    }, {"area_unavailable_reason": area_reason, "turn_count": turns,
        "turn_method": TURN_METHOD,
        "turn_simplify_tolerance_m": config.turn_simplify_tolerance_m,
        "turn_vertices_considered": len(angles)}


def _route_turn_angles(route_line: LineString, config) -> list[float]:
    """
    Tính góc đổi hướng trên toàn bộ polyline của route.

    route_line phải ở hệ tọa độ mét (ví dụ UTM),
    không phải kinh độ/vĩ độ EPSG:4326.

    Đơn giản hóa Douglas–Peucker trước khi đo góc, để một khúc cua được vẽ bằng nhiều
    đỉnh dày (mỗi góc nhỏ hơn ngưỡng) vẫn được nhận diện, và các đỉnh lệch do nhiễu số hóa
    không bị cộng vào tổng góc.
    """

    tolerance = config.turn_simplify_tolerance_m

    # Đơn giản hóa hình học để giảm nhiễu từ OSM.
    simplified = route_line.simplify(
        tolerance,
        preserve_topology=False,
    )

    coords = list(simplified.coords)

    if len(coords) < 3:
        return []

    # Xác định route có khép kín hay không.
    closed = (
        math.hypot(
            coords[0][0] - coords[-1][0],
            coords[0][1] - coords[-1][1],
        ) <= 1e-6
    )

    if closed:
        coords = coords[:-1]

    n = len(coords)

    if n < 3:
        return []

    def angle_at(prev, current, nxt):
        vx = current[0] - prev[0]
        vy = current[1] - prev[1]

        wx = nxt[0] - current[0]
        wy = nxt[1] - current[1]

        norm_v = math.hypot(vx, vy)
        norm_w = math.hypot(wx, wy)

        if norm_v <= 1e-9 or norm_w <= 1e-9:
            return 0.0

        cosine = (
            vx * wx + vy * wy
        ) / (norm_v * norm_w)

        cosine = max(-1.0, min(1.0, cosine))

        return math.degrees(math.acos(cosine))

    angles = []

    if closed:
        # Mỗi đỉnh của chu trình được xét đúng một lần.
        for i in range(n):
            angles.append(
                angle_at(
                    coords[(i - 1) % n],
                    coords[i],
                    coords[(i + 1) % n],
                )
            )
    else:
        # Route mở: không tính góc tại hai đầu mút.
        for i in range(1, n - 1):
            angles.append(
                angle_at(
                    coords[i - 1],
                    coords[i],
                    coords[i + 1],
                )
            )

    return angles
