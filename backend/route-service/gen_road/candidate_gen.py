"""Candidate filtering and state extension shared by A2/A3."""
from typing import Iterable
from .geo_utils import bearing_deg, haversine_m
from .graph_core import RoadGraph
from .models import Candidate, RouteState, physical_key
from .scoring import candidate_score


def generate_candidates(graph: RoadGraph, state: RouteState, params, d_target: float, r_search: float, counters=None) -> list[Candidate]:
    items = []
    start = state.path_nodes[0]
    for node in graph.nodes:
        if node == start or node in state.visited_nodes or graph.degree(node) == 0:
            continue
        if not (params.config.r_min <= haversine_m(graph.point(state.current_node), graph.point(node)) <= r_search):
            continue
        items.append(candidate_score(graph, state, node, d_target, params.config.r_min, r_search, params.config.eta))
    if counters:
        counters.candidate_evaluations += len(items)
    return sorted(items, key=lambda c: (-c.score, repr(c.node)))[:params.config.max_candidates]


def extend_state(graph: RoadGraph, state: RouteState, segment, candidate) -> RouteState:
    nodes = list(state.path_nodes)
    nodes.extend(segment.nodes[1:])
    edges = list(state.path_edges)
    edges.extend(segment.edges)
    visited = frozenset(set(state.visited_nodes).union(segment.nodes[1:]))
    used = frozenset(set(state.used_edges).union(physical_key(u, v) for u, v in segment.edges))
    # Heading follows the last traversed edge, not the straight chord to candidate.
    heading = (bearing_deg(graph.point(segment.nodes[-2]), graph.point(segment.nodes[-1]))
               if len(segment.nodes) >= 2 else state.incoming_heading)
    return RouteState(candidate, visited, used, nodes, edges, state.distance + segment.length_m,
                      state.depth + 1, heading)

