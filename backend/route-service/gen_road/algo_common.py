"""Internal helpers for the three algorithm implementations."""
import time
from .models import Counters, Route, RouteState, RoutingStatus
from .routing import a_star
from .validation import validate_route


def deadline_for(params):
    return time.monotonic() + params.config.time_limit_s


def route_from(state, closure, algorithm):
    nodes = list(state.path_nodes) + list(closure.nodes[1:])
    edges = list(state.path_edges) + list(closure.edges)
    return Route(nodes, edges, state.distance + closure.length_m, algorithm)


def closure_for(graph, state, start, deadline, counters):
    counters.astar_calls += 1
    counters.closure_routing_calls += 1
    return a_star(graph, state.current_node, start,
                  avoid_nodes=state.visited_nodes - {state.current_node, start},
                  avoid_edges=state.used_edges, deadline=deadline)

