"""Shared typed data models."""
from dataclasses import dataclass, field
from enum import Enum
from typing import Any, Hashable, Optional

NodeId = Hashable
PhysicalEdge = tuple[NodeId, NodeId]


def physical_key(u: NodeId, v: NodeId) -> PhysicalEdge:
    try:
        return (u, v) if u <= v else (v, u)
    except TypeError:
        return (u, v) if repr(u) <= repr(v) else (v, u)


class RoutingStatus(str, Enum):
    FOUND = "found"
    NO_PATH = "no_path"
    TIMEOUT = "timeout"


@dataclass(frozen=True)
class PathResult:
    status: RoutingStatus
    nodes: tuple[NodeId, ...] = ()
    edges: tuple[tuple[NodeId, NodeId], ...] = ()
    length_m: float = 0.0

    @property
    def found(self) -> bool:
        return self.status is RoutingStatus.FOUND


@dataclass
class RouteState:
    current_node: NodeId
    visited_nodes: frozenset[NodeId]
    used_edges: frozenset[PhysicalEdge]
    path_nodes: list[NodeId]
    path_edges: list[tuple[NodeId, NodeId]]
    distance: float
    depth: int
    incoming_heading: Optional[float] = None

    @classmethod
    def initial(cls, start: NodeId) -> "RouteState":
        return cls(start, frozenset({start}), frozenset(), [start], [], 0.0, 0, None)


@dataclass(frozen=True)
class Candidate:
    node: NodeId
    score: float
    f_distance: float
    f_closure: float
    f_turn: float
    f_junction: float
    p_deadend: float
    p_overlap: float


@dataclass
class Route:
    nodes: list[NodeId]
    edges: list[tuple[NodeId, NodeId]]
    distance_m: float
    algorithm: str = ""
    metadata: dict[str, Any] = field(default_factory=dict)


@dataclass
class Counters:
    astar_calls: int = 0
    extension_routing_calls: int = 0
    closure_routing_calls: int = 0
    states_expanded: int = 0
    candidate_evaluations: int = 0
    branches_pruned: int = 0
    candidates_pruned_lower_bound: int = 0
    beam_pruned_states: int = 0
    parent_pruned_states: int = 0
    validation_failures: int = 0
    astar_failures: int = 0
    closure_failures: int = 0
    backtracks: int = 0
    timeouts: int = 0
    elapsed_s: float = 0.0
    stop_reason: str = ""
