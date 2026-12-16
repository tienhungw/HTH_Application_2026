"""Hard checks for simple, physically edge-disjoint closed routes."""
import math
from .graph_core import RoadGraph
from .models import Route, physical_key


def validate_route(route: Route, graph: RoadGraph, start, d_min: float, d_max: float) -> tuple[bool, str]:
    if start not in graph or len(route.nodes) < 3 or route.nodes[0] != start or route.nodes[-1] != start:
        return False, "not_closed"
    expected = list(zip(route.nodes, route.nodes[1:]))
    if list(route.edges) != expected:
        return False, "edge_node_mismatch"
    if len(route.nodes[:-1]) != len(set(route.nodes[:-1])):
        return False, "repeated_node"
    keys = [physical_key(u, v) for u, v in expected]
    if len(keys) != len(set(keys)):
        return False, "repeated_physical_edge"
    actual_length = 0.0
    for u, v in expected:
        if not graph.graph.has_edge(u, v):
            return False, "invalid_edge"
        try:
            actual_length += graph.length(u, v)
        except (ValueError, TypeError, OverflowError):
            return False, "invalid_length"
    if not math.isfinite(route.distance_m) or not math.isclose(route.distance_m, actual_length, rel_tol=1e-9, abs_tol=1e-5):
        return False, "length_mismatch"
    if not (math.isfinite(d_min) and math.isfinite(d_max) and 0 <= d_min <= d_max and d_min <= actual_length <= d_max):
        return False, "distance"
    return True, "ok"
