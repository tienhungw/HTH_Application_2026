"""Unified output contract for A1/A2/A3 and downstream route datasets.

This is an additive adapter: existing algorithm run() signatures remain unchanged.
Place in gen_road/route_output_contract.py and import from gen_road.route_output_contract.
"""
from __future__ import annotations

from dataclasses import asdict, dataclass, field
from datetime import datetime, timezone
from hashlib import sha256
from typing import Any, Iterable
import json
import math
import uuid

from .models import Route, Counters, physical_key
from .validation import validate_route

SCHEMA_VERSION = "1.0"


def canonical_cycle_key(nodes: list[Any]) -> str:
    """Rotation/direction invariant key for the same simple physical cycle.

    The route must already have been validated. Distinct cycles sharing edges
    but with different traversal sequences get different keys.
    """
    if len(nodes) < 4 or nodes[0] != nodes[-1]:
        raise ValueError("Expected a closed cycle with >= 3 distinct nodes")
    seq = [str(n) for n in nodes[:-1]]
    rotations = []
    for s in (seq, seq[::-1]):
        rotations.extend(tuple(s[i:] + s[:i]) for i in range(len(s)))
    encoded = json.dumps(min(rotations), ensure_ascii=False, separators=(",", ":"))
    return sha256(encoded.encode("utf-8")).hexdigest()


def physical_edge_set(route: Route) -> frozenset[tuple[str, str]]:
    return frozenset(tuple(map(str, physical_key(u, v))) for u, v in route.edges)


def edge_jaccard(a: Route, b: Route) -> float:
    """Simple edge-set similarity (unweighted); use weighted overlap later."""
    ea, eb = physical_edge_set(a), physical_edge_set(b)
    return len(ea & eb) / len(ea | eb) if ea or eb else 1.0


@dataclass(frozen=True)
class RouteRecord:
    route_id: str
    request_id: str
    schema_version: str
    algorithm: str
    algorithm_version: str
    seed: int | None
    start_node: Any
    target_distance_m: float
    tolerance: float
    nodes: list[Any]
    edges: list[tuple[Any, Any]]
    distance_m: float
    distance_error_pct: float
    cycle_key: str
    valid: bool
    validation_reason: str
    created_at_utc: str
    graph_version: str | None = None
    features: dict[str, float | int | None] = field(default_factory=dict)
    label: float | None = None
    label_source: str | None = None
    extra: dict[str, Any] = field(default_factory=dict)

    def to_dict(self) -> dict[str, Any]:
        return asdict(self)


@dataclass(frozen=True)
class AlgorithmRunRecord:
    request_id: str
    algorithm: str
    algorithm_version: str
    start_node: Any
    target_distance_m: float
    tolerance: float
    seed: int | None
    time_limit_s: float
    max_routes: int
    counters: dict[str, Any]
    route_ids: list[str]
    graph_version: str | None = None
    schema_version: str = SCHEMA_VERSION


def adapt_algorithm_output(
    *, graph, start, params, algorithm: str, algorithm_version: str,
    routes: Iterable[Route], counters: Counters,
    request_id: str | None = None, graph_version: str | None = None,
) -> tuple[AlgorithmRunRecord, list[RouteRecord]]:
    """Convert existing (list[Route], Counters) without modifying A1/A2/A3.

    Invalid routes are not silently dropped; they remain marked invalid.
    Exact duplicates within this run are removed by cycle_key.
    """
    if algorithm not in {"A1", "A2", "A3"}:
        raise ValueError(f"Unknown algorithm: {algorithm}")
    request_id = request_id or str(uuid.uuid4())
    now = datetime.now(timezone.utc).isoformat()
    result: list[RouteRecord] = []
    seen: set[str] = set()
    for route in routes:
        ok, reason = validate_route(route, graph, start, params.d_min, params.d_max)
        key = canonical_cycle_key(route.nodes) if ok else sha256(
            json.dumps(route.nodes, default=str).encode("utf-8")
        ).hexdigest()
        if key in seen:
            continue
        seen.add(key)
        result.append(RouteRecord(
            route_id=str(uuid.uuid4()), request_id=request_id,
            schema_version=SCHEMA_VERSION, algorithm=algorithm,
            algorithm_version=algorithm_version,
            seed=getattr(params, "seed", None), start_node=start,
            target_distance_m=float(params.d_target), tolerance=float(params.tolerance),
            nodes=list(route.nodes), edges=list(route.edges),
            distance_m=float(route.distance_m),
            distance_error_pct=100.0 * abs(route.distance_m - params.d_target) / params.d_target,
            cycle_key=key, valid=ok, validation_reason=reason,
            created_at_utc=now, graph_version=graph_version,
            extra={"algorithm_route_metadata": dict(route.metadata)},
        ))
    run = AlgorithmRunRecord(
        request_id=request_id, algorithm=algorithm,
        algorithm_version=algorithm_version, start_node=start,
        target_distance_m=float(params.d_target), tolerance=float(params.tolerance),
        seed=getattr(params, "seed", None),
        time_limit_s=float(params.config.time_limit_s),
        max_routes=int(params.config.max_routes),
        counters=asdict(counters), route_ids=[r.route_id for r in result],
        graph_version=graph_version,
    )
    return run, result
