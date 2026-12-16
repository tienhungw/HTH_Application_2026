"""Baseline Candidate Score and A2 State Score."""
from typing import Iterable
from .geo_utils import bearing_deg, haversine_m, turn_delta_deg
from .graph_core import RoadGraph
from .models import Candidate, RouteState, physical_key


def _point_to_segment_m(point, a, b):
    """Local tangent-plane approximation in metres for a short street segment."""
    import math
    lat0 = math.radians(point[0])
    def xy(q):
        return ((q[1] - point[1]) * 111_195.0 * math.cos(lat0),
                (q[0] - point[0]) * 111_195.0)
    ax, ay = xy(a)
    bx, by = xy(b)
    dx, dy = bx - ax, by - ay
    t = max(0.0, min(1.0, -(ax * dx + ay * dy) / (dx * dx + dy * dy))) if dx * dx + dy * dy else 0.0
    return math.hypot(ax + t * dx, ay + t * dy)


def _edge_polyline(graph, u, v):
    """Cached wrapper: polyline của một cạnh không đổi trong suốt một request.

    Bản gốc parse lại GeoJSON (cả con đường) mỗi lần được gọi, và hàm này bị
    gọi hàng triệu lần trong overlap_penalty. Kết quả giữ nguyên.
    """
    cache = graph.__dict__.setdefault('_polyline_cache', {})
    key = (u, v)
    pts = cache.get(key)
    if pts is None:
        pts = _edge_polyline_uncached(graph, u, v)
        cache[key] = pts
    return pts


def _edge_polyline_uncached(graph, u, v):
    """Use edge GeoJSON only when its endpoints match the graph arc.

    Road geometry from the DB may represent a whole road rather than an
    individual graph edge; in that case fall back to its endpoint chord.
    """
    import json
    geom = graph.edge_geometry(u, v) if graph.graph.has_edge(u, v) else None
    if geom is None and graph.graph.has_edge(v, u):
        geom = graph.edge_geometry(v, u)
    if geom:
        try:
            obj = json.loads(geom) if isinstance(geom, str) else geom
            coords = obj.get("coordinates", [])
            if obj.get("type") == "LineString" and len(coords) >= 2:
                pts = [(float(c[1]), float(c[0])) for c in coords]
                a, b = graph.point(u), graph.point(v)
                if (haversine_m(pts[0], a) <= 2 and haversine_m(pts[-1], b) <= 2):
                    return pts
                if (haversine_m(pts[0], b) <= 2 and haversine_m(pts[-1], a) <= 2):
                    return pts[::-1]
        except (TypeError, ValueError, IndexError, KeyError):
            pass
    return [graph.point(u), graph.point(v)]


def overlap_penalty(graph: RoadGraph, node, used_edges: Iterable, radius_m: float = 50.0) -> float:
    edges = list(used_edges)
    if not edges:
        return 0.0
    p = graph.point(node)
    near = 0
    for u, v in edges:
        polyline = _edge_polyline(graph, u, v)
        distance = min(_point_to_segment_m(p, a, b) for a, b in zip(polyline, polyline[1:]))
        if distance <= radius_m:
            near += 1
    return min(1.0, near / len(edges))


def overlap_penalties(graph: RoadGraph, nodes, used_edges: Iterable, radius_m: float = 50.0) -> dict:
    """Tính overlap_penalty cho nhiều node cùng lúc, kết quả GIỐNG HỆT bản đơn.

    Thay vì mỗi node lặp qua mọi cạnh đã dùng (O(N·E)), mỗi đoạn polyline chỉ
    xét các node nằm trong bbox của nó nới rộng ~radius (lọc bảo thủ, nới
    thêm 10%), rồi dùng đúng _point_to_segment_m như bản gốc để đếm.
    """
    import math
    edges = list(used_edges)
    nodes = list(nodes)
    if not edges:
        return {n: 0.0 for n in nodes}
    if not nodes:
        return {}
    pts = {n: graph.point(n) for n in nodes}
    lat_ref = sum(p[0] for p in pts.values()) / len(pts)
    m_lat = radius_m * 1.10 / 111_195.0
    # cos(lat) thay đổi không đáng kể trong vùng vài km; nới 10% để an toàn.
    m_lon = radius_m * 1.10 / (111_195.0 * max(0.2, math.cos(math.radians(lat_ref)) - 0.01))
    cell_lat, cell_lon = max(m_lat, 1e-6), max(m_lon, 1e-6)
    grid = {}
    for n, (la, lo) in pts.items():
        grid.setdefault((int(math.floor(la / cell_lat)), int(math.floor(lo / cell_lon))), []).append(n)
    near = dict.fromkeys(nodes, 0)
    for u, v in edges:
        polyline = _edge_polyline(graph, u, v)
        segs = list(zip(polyline, polyline[1:]))
        la0 = min(p[0] for p in polyline) - m_lat
        la1 = max(p[0] for p in polyline) + m_lat
        lo0 = min(p[1] for p in polyline) - m_lon
        lo1 = max(p[1] for p in polyline) + m_lon
        for gi in range(int(math.floor(la0 / cell_lat)), int(math.floor(la1 / cell_lat)) + 1):
            for gj in range(int(math.floor(lo0 / cell_lon)), int(math.floor(lo1 / cell_lon)) + 1):
                for n in grid.get((gi, gj), ()):
                    p = pts[n]
                    if not (la0 <= p[0] <= la1 and lo0 <= p[1] <= lo1):
                        continue
                    if min(_point_to_segment_m(p, a, b) for a, b in segs) <= radius_m:
                        near[n] += 1
    total = len(edges)
    return {n: min(1.0, c / total) for n, c in near.items()}


def candidate_score(graph: RoadGraph, state: RouteState, node, d_target: float,
                    r_min: float, r_search: float, eta: float = 1.3,
                    overlap: float | None = None) -> Candidate:
    current_geo = haversine_m(graph.point(state.current_node), graph.point(node))
    step = min(r_search, max(r_min, (d_target - state.distance) / 3.0))
    f_distance = max(0.0, 1.0 - abs(current_geo - step) / step) if step > 0 else 0.0
    est_total = state.distance + eta * current_geo + eta * haversine_m(graph.point(node), graph.point(_start_node(state)))
    f_closure = max(0.0, 1.0 - abs(est_total - d_target) / d_target)
    if state.incoming_heading is None:
        f_turn = 1.0
    else:
        f_turn = 1.0 - turn_delta_deg(state.incoming_heading, bearing_deg(graph.point(state.current_node), graph.point(node))) / 180.0
    degree = graph.degree(node)
    if overlap is None:
        overlap = overlap_penalty(graph, node, state.used_edges)
    return Candidate(node, 0.20*f_distance + 0.30*f_closure + 0.15*f_turn +
                     0.10*(1.0 if degree >= 3 else 0.0) - 0.10*overlap -
                     0.05*(1.0 if degree == 1 else 0.0), f_distance, f_closure, f_turn,
                     1.0 if degree >= 3 else 0.0, 1.0 if degree == 1 else 0.0,
                     overlap)


def _start_node(state: RouteState):
    return state.path_nodes[0]


def state_score(state: RouteState, closure_length: float, candidate: Candidate, d_target: float) -> float:
    total = state.distance + closure_length
    f_closure_state = max(0.0, 1.0 - abs(total - d_target) / d_target)
    return 0.4 * f_closure_state + 0.2 * candidate.score

