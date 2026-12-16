"""A* shortest-path routing with an admissible, graph-calibrated heuristic."""
import heapq
import itertools
import math
import time
from typing import Iterable, Optional

from .geo_utils import haversine_m
from .graph_core import RoadGraph
from .models import PathResult, RoutingStatus


def _safe_heuristic_scale(graph):
    """Find alpha <= length_m / geodesic_m for every traversable arc.

    Then alpha * geodesic(u, goal) is admissible by the triangle
    inequality. If any geometry/weight is invalid, safely fall back to 0.
    """
    alpha = 1.0
    for u, v in graph.graph.edges():
        length = graph.length(u, v)
        if not math.isfinite(length) or length < 0:
            raise ValueError(f"Invalid length_m for edge {u!r}->{v!r}: {length!r}")
        direct = haversine_m(graph.point(u), graph.point(v))
        if not math.isfinite(direct) or direct < 0:
            return 0.0
        if direct > 0:
            alpha = min(alpha, length / direct)
    # Slightly reduce scale to protect against floating-point rounding.
    return max(0.0, alpha * (1.0 - 1e-12))


def a_star(
    graph: RoadGraph,
    source,
    target,
    avoid_nodes: Iterable = (),
    avoid_edges: Iterable = (),
    deadline: Optional[float] = None,
) -> PathResult:
    """A* minimizing total length_m, respecting excluded nodes/physical edges."""
    blocked_nodes = frozenset(avoid_nodes)
    blocked_edges = frozenset(avoid_edges)
    if source not in graph or target not in graph or source in blocked_nodes or target in blocked_nodes:
        return PathResult(RoutingStatus.NO_PATH)
    if deadline is not None and time.monotonic() >= deadline:
        return PathResult(RoutingStatus.TIMEOUT)
    if source == target:
        return PathResult(RoutingStatus.FOUND, (source,), (), 0.0)

    scale = _safe_heuristic_scale(graph)
    goal_point = graph.point(target)
    h_cache = {target: 0.0}

    def heuristic(node):
        if node not in h_cache:
            h_cache[node] = scale * haversine_m(graph.point(node), goal_point)
        return h_cache[node]

    tie = itertools.count()
    g_score = {source: 0.0}
    parent = {}
    heap = [(heuristic(source), next(tie), 0.0, source)]

    while heap:
        if deadline is not None and time.monotonic() >= deadline:
            return PathResult(RoutingStatus.TIMEOUT)
        _, _, cost, u = heapq.heappop(heap)
        if cost != g_score.get(u):
            continue
        if u == target:
            nodes = [u]
            while nodes[-1] != source:
                nodes.append(parent[nodes[-1]])
            nodes.reverse()
            edges = tuple(zip(nodes, nodes[1:]))
            return PathResult(RoutingStatus.FOUND, tuple(nodes), edges, cost)
        for v in graph.graph.successors(u):
            if v in blocked_nodes or graph.physical_key(u, v) in blocked_edges:
                continue
            tentative_g = cost + graph.length(u, v)
            if tentative_g < g_score.get(v, float("inf")):
                g_score[v] = tentative_g
                parent[v] = u
                heapq.heappush(heap, (tentative_g + heuristic(v), next(tie), tentative_g, v))
    return PathResult(RoutingStatus.NO_PATH)
