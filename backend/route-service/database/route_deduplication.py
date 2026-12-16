"""Deduplicate route candidates within ONE request, prioritizing A1 over A2/A3.

Exact duplicate = same ordered edge_id sequence AND same directed node traversal.
Different traversal direction or cyclic rotation is not treated as identical.
"""
from dataclasses import dataclass
from typing import Any
from .route_edges import OrderedRouteEdges, extract_ordered_route_edges

_PRIORITY = {"A1": 0, "A2": 1, "A3": 2}


@dataclass(frozen=True)
class RouteCandidate:
    algorithm: str
    route: Any
    ordered: OrderedRouteEdges


def deduplicate_routes(routes_by_algorithm: dict[str, list], graph: Any) -> list[RouteCandidate]:
    """Return retained candidates; never mutate algorithm outputs.

    Process A1 before A2 regardless of input dict order. A duplicate A2 is dropped.
    Call separately for each route request (not across requests).
    """
    retained = []
    seen = set()
    for algorithm in sorted(routes_by_algorithm, key=lambda a: (_PRIORITY.get(a, 999), a)):
        for route in routes_by_algorithm[algorithm]:
            ordered = extract_ordered_route_edges(route, graph)
            key = (ordered.node_ids, ordered.edge_ids)
            if key in seen:
                continue
            seen.add(key)
            retained.append(RouteCandidate(algorithm, route, ordered))
    return retained
