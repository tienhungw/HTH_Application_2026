"""OW1: tuyến chạy thẳng từ A tới một điểm B cách khoảng X km theo đường đi (kết thúc ở B).

1. Đồ thị con bán kính target × 1.1; node xuất phát là node gần nhất trong 200 m có ít nhất 1 cạnh ra.
2. Trọng số cost = length_m × penalty(highway): đường lớn đắt hơn, đường đi bộ rẻ hơn.
3. Dijkstra theo cost từ node xuất phát (cutoff target × 1.6 × 1.15), tính độ dài thật của từng đường đi.
4. Ứng viên: node có độ dài thật trong [target × (1 − tol), target × (1 + tol)].
5. Chia 12 hướng (30°) theo góc từ điểm xuất phát tới node đích; mỗi hướng ưu tiên độ dài gần target nhất,
   lấy luân phiên giữa các hướng tối đa max_routes tuyến, bỏ tuyến trùng (Jaccard tập cạnh >= 0.85).
6. Không đủ tuyến thì nới tol lên 0.20 một lần.
7. Kiểm tra: đường đi đơn, mọi cạnh có trong đồ thị, độ dài trong khoảng.
"""
import math
import time
from collections import defaultdict

import networkx as nx

from gen_road.geo_utils import bearing_deg, haversine_m
from gen_road.graph_core import RoadGraph
from gen_road.models import Counters, Route, physical_key

ALGORITHM = "OW1"
RADIUS_FACTOR = 1.1
START_SEARCH_RADIUS_M = 200.0
MAX_SNAP_M = 500.0
COST_CUTOFF_FACTOR = 1.6 * 1.15
SECTOR_DEG = 30.0
SECTORS = int(360 / SECTOR_DEG)
RETRY_TOLERANCE = 0.20
DUPLICATE_JACCARD = 0.85
# Ít hơn số tuyến hiển thị cho app thì nới dung sai
MIN_ROUTES_BEFORE_RETRY = 5
# Mỗi hướng chỉ xét vài ứng viên gần target nhất (các node lân cận cho đường đi gần như trùng nhau)
CANDIDATES_PER_SECTOR = 8

MAJOR_PENALTY = 1.6
TERTIARY_PENALTY = 1.2
FOOT_PENALTY = 0.85
_FOOT_HIGHWAYS = frozenset({"footway", "pedestrian", "path"})
_MAJOR_HIGHWAYS = frozenset({"primary", "secondary"})


def penalty(highway) -> float:
    h = str(highway).strip().lower() if highway is not None else ""
    if h in _MAJOR_HIGHWAYS or h.endswith("_link"):
        return MAJOR_PENALTY
    if h == "tertiary":
        return TERTIARY_PENALTY
    if h in _FOOT_HIGHWAYS:
        return FOOT_PENALTY
    return 1.0


def _cost(u, v, data) -> float:
    return float(data["length_m"]) * penalty(data.get("highway"))


def select_one_way_start(graph: RoadGraph, lat: float, lon: float):
    """Node gần nhất trong 200 m có ít nhất 1 cạnh ra; xa mạng đường hơn 500 m thì ValueError như select_start."""
    if not graph.graph.nodes:
        raise ValueError("Đồ thị rỗng, không chọn được node start")
    origin = (lat, lon)
    ranked = sorted((haversine_m(origin, graph.point(n)), str(n), n) for n in graph.nodes)
    nearest_d = ranked[0][0]
    if nearest_d > MAX_SNAP_M:
        raise ValueError(f"Toạ độ ({lat}, {lon}) cách node gần nhất {nearest_d:.0f} m, vượt ngưỡng {MAX_SNAP_M:.0f} m")
    for limit in (START_SEARCH_RADIUS_M, MAX_SNAP_M):
        for d, _, n in ranked:
            if d > limit:
                break
            if any(v != n for v in graph.graph.successors(n)):
                return n, d
    raise ValueError(f"Không có node có cạnh ra trong {MAX_SNAP_M:.0f} m quanh ({lat}, {lon})")


def edge_set(route: Route) -> frozenset:
    return frozenset(physical_key(u, v) for u, v in route.edges)


def jaccard(a: frozenset, b: frozenset) -> float:
    union = len(a | b)
    return len(a & b) / union if union else 1.0


def is_duplicate(keys: frozenset, kept: list[frozenset], threshold: float = DUPLICATE_JACCARD) -> bool:
    return any(jaccard(keys, other) >= threshold for other in kept)


def validate_path(route: Route, graph: RoadGraph, d_min: float, d_max: float) -> tuple[bool, str]:
    nodes = route.nodes
    if len(nodes) < 2 or len(set(nodes)) != len(nodes):
        return False, "repeated_node"
    if list(route.edges) != list(zip(nodes, nodes[1:])):
        return False, "edge_node_mismatch"
    length = 0.0
    for u, v in route.edges:
        if not graph.graph.has_edge(u, v):
            return False, "invalid_edge"
        length += graph.length(u, v)
    if not math.isclose(length, route.distance_m, rel_tol=1e-9, abs_tol=1e-5):
        return False, "length_mismatch"
    if not d_min <= length <= d_max:
        return False, "distance"
    return True, "ok"


def _shortest_tree(graph: RoadGraph, start, d_target: float):
    """Đường đi ít cost nhất tới mọi node và độ dài thật (mét) của chúng."""
    dist, paths = nx.single_source_dijkstra(graph.graph, start, cutoff=d_target * COST_CUTOFF_FACTOR, weight=_cost)
    length = {start: 0.0}
    # Cây đường đi ngắn nhất: paths[n][:-1] là đường đi tới node liền trước n
    for node in sorted(dist, key=dist.get):
        if node == start:
            continue
        prev = paths[node][-2]
        length[node] = length[prev] + graph.length(prev, node)
    return paths, length


def _select(graph, start, paths, length, d_target, tolerance, max_routes, counters):
    d_min, d_max = d_target * (1 - tolerance), d_target * (1 + tolerance)
    origin = graph.point(start)
    by_sector = defaultdict(list)
    for node, real in length.items():
        if node != start and d_min <= real <= d_max:
            sector = int(bearing_deg(origin, graph.point(node)) // SECTOR_DEG) % SECTORS
            by_sector[sector].append((abs(real - d_target), str(node), node))
    counters.candidate_evaluations += sum(len(v) for v in by_sector.values())
    queues = {s: sorted(c)[:CANDIDATES_PER_SECTOR] for s, c in by_sector.items()}
    # Hướng có ứng viên sát target nhất đi trước
    order = sorted(queues, key=lambda s: queues[s][0])
    routes, kept = [], []
    while len(routes) < max_routes and any(queues[s] for s in order):
        for sector in order:
            if len(routes) >= max_routes or not queues[sector]:
                continue
            _, _, node = queues[sector].pop(0)
            nodes = list(paths[node])
            route = Route(nodes, list(zip(nodes, nodes[1:])), length[node], ALGORITHM,
                          {"direction_sector": sector, "bearing_deg": round(bearing_deg(origin, graph.point(node)), 1)})
            ok, _ = validate_path(route, graph, d_min, d_max)
            if not ok:
                counters.validation_failures += 1
                continue
            keys = edge_set(route)
            if is_duplicate(keys, kept):
                counters.branches_pruned += 1
                continue
            kept.append(keys)
            routes.append(route)
    return routes


def generate(graph: RoadGraph, start, d_target: float, *, tolerance: float = 0.10, max_routes: int = 10,
             retry_tolerance: float = RETRY_TOLERANCE) -> tuple[list[Route], Counters, float]:
    """Trả (tuyến, bộ đếm, dung sai đã dùng)."""
    began = time.monotonic()
    counters = Counters()
    if start not in graph:
        raise ValueError(f"Start node {start!r} is absent from graph")
    paths, length = _shortest_tree(graph, start, d_target)
    counters.states_expanded = len(length)
    used = tolerance
    routes = _select(graph, start, paths, length, d_target, tolerance, max_routes, counters)
    if len(routes) < min(MIN_ROUTES_BEFORE_RETRY, max_routes) and retry_tolerance > tolerance:
        used = retry_tolerance
        counters.backtracks += 1
        routes = _select(graph, start, paths, length, d_target, retry_tolerance, max_routes, counters)
    counters.elapsed_s = time.monotonic() - began
    counters.stop_reason = "max_routes" if len(routes) >= max_routes else "exhausted"
    return routes, counters, used
