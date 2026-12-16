"""Transactional persistence of a single generation request; no algorithm modifications."""
from dataclasses import asdict, is_dataclass
from datetime import datetime, timezone
import json
import math
import uuid

from .route_deduplication import deduplicate_routes
from .route_edges import verify_edges_in_database


def _jsonable(value):
    if is_dataclass(value):
        value = asdict(value)
    return json.dumps(value, default=str, allow_nan=False)


def _line_coordinates(graph, node_ids):
    coords = []
    for node in node_ids:
        lat, lon = graph.point(node)
        if not (math.isfinite(lat) and math.isfinite(lon)):
            raise ValueError(f"Invalid coordinates for node {node}")
        coords.append([lon, lat])
    if len(coords) < 2 or len(set(map(tuple, coords))) < 2:
        raise ValueError("Route geometry requires two distinct points")
    return json.dumps({"type": "LineString", "coordinates": coords})


def _estimated_time(graph, ordered):
    """Sum edge travel_time_sec only if every selected arc provides it."""
    raw = graph.graph
    values = [raw[u][v].get("travel_time_sec") for u, v in ordered.directed_steps]
    if any(x is None for x in values):
        return None
    seconds = sum(float(x) for x in values)
    if not math.isfinite(seconds) or seconds < 0:
        raise ValueError("Invalid estimated travel time")
    return seconds


# v27.1 (protocol 03c.3e, mục Lưu trữ): SYNTHETIC (bộ dữ liệu tổng hợp 03A.2), SURVEY (công cụ khảo sát),
# MANUAL (chạy thử bằng tay). route-service thêm APP: request từ người dùng app, không lẫn vào tập 03A.2.
REQUEST_SOURCES = ("SYNTHETIC", "SURVEY", "MANUAL", "APP")


def _check_source(request_source):
    if request_source not in REQUEST_SOURCES:
        raise ValueError(f"request_source must be one of {REQUEST_SOURCES}: {request_source!r}")


def persist_generation(*, db, graph, lat, lon, start_node, params,
                       routes_by_algorithm, counters_by_algorithm,
                       algorithm_versions=None, request_source="SYNTHETIC"):
    """Atomically save request, run statistics and de-duplicated routes.

    Only completed generation outputs are accepted. If verification or INSERT fails,
    the entire request is rolled back. Call separately for each user request.
    Cần cột road_network.route_requests.request_source (migrations/V3__final_route_pipeline.sql).
    """
    _check_source(request_source)
    with db.connection() as conn:
        try:
            with conn.cursor() as cur:
                result = persist_generation_with_cursor(
                    cur, graph=graph, lat=lat, lon=lon, start_node=start_node, params=params,
                    routes_by_algorithm=routes_by_algorithm,
                    counters_by_algorithm=counters_by_algorithm,
                    algorithm_versions=algorithm_versions, request_source=request_source)
            conn.commit()
        except Exception:
            conn.rollback()
            raise
    result.pop("route_ids")
    return result


def persist_generation_with_cursor(cur, *, graph, lat, lon, start_node, params,
                                   routes_by_algorithm, counters_by_algorithm,
                                   algorithm_versions=None, candidates=None, request_source="SYNTHETIC"):
    """Same INSERTs as persist_generation on a caller-owned cursor (caller commits/rolls back).

    candidates: already de-duplicated RouteCandidate list (e.g. open OW1 routes); default
    deduplicate_routes(routes_by_algorithm). Result adds route_ids in candidate order.
    """
    _check_source(request_source)
    algorithm_versions = algorithm_versions or {}
    algorithms = tuple(routes_by_algorithm)
    if not algorithms or set(algorithms) != set(counters_by_algorithm):
        raise ValueError("Algorithm routes and counters must have matching nonempty keys")
    if candidates is None:
        candidates = deduplicate_routes(routes_by_algorithm, graph)
    request_id = uuid.uuid4()
    run_ids = {algorithm: uuid.uuid4() for algorithm in algorithms}
    counts = {algorithm: 0 for algorithm in algorithms}
    route_ids = []
    # Verify every retained edge against its source record BEFORE inserting.
    for candidate in candidates:
        verify_edges_in_database(cur, candidate.ordered)
    cur.execute(
        """INSERT INTO road_network.route_requests
           (request_id, start_node, start_point, target_distance_m, tolerance,
            distance_min_m, distance_max_m, max_routes_per_algorithm,
            requested_algorithms, request_source)
           VALUES (%s,%s,ST_SetSRID(ST_MakePoint(%s,%s),4326),%s,%s,%s,%s,%s,%s,%s)""",
        (str(request_id), int(start_node), float(lon), float(lat),
         float(params.d_target), float(params.tolerance),
         float(params.d_min), float(params.d_max),
         int(params.config.max_routes), list(algorithms), request_source),
    )
    for algorithm in algorithms:
        counters = counters_by_algorithm[algorithm]
        counters_dict = asdict(counters) if is_dataclass(counters) else dict(counters)
        reason = str(counters_dict.get("stop_reason", ""))
        status = "timeout" if reason.lower() == "timeout" else "completed"
        cur.execute(
            """INSERT INTO road_network.algorithm_runs
               (run_id, request_id, algorithm, algorithm_version, status,
                stop_reason, routes_count, elapsed_s, counters, parameters,
                finished_at)
               VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s::jsonb,%s::jsonb,%s)""",
            (str(run_ids[algorithm]), str(request_id), algorithm,
             algorithm_versions.get(algorithm), status, reason, 0,
             counters_dict.get("elapsed_s"), _jsonable(counters_dict),
             _jsonable({"target_distance_m": params.d_target,
                        "tolerance": params.tolerance,
                        "max_routes": params.config.max_routes,
                        "time_limit_s": params.config.time_limit_s}),
             datetime.now(timezone.utc)),
        )
    for candidate in candidates:
        algorithm, route, ordered = candidate.algorithm, candidate.route, candidate.ordered
        counts[algorithm] += 1
        route_id = uuid.uuid4()
        route_ids.append(str(route_id))
        cur.execute(
            """INSERT INTO road_network.generated_routes
               (route_id, run_id, request_id, route_index, distance_m,
                estimated_time_sec, geom, node_ids, edge_ids, road_ids,
                route_metadata)
               VALUES (%s,%s,%s,%s,%s,%s,ST_GeomFromGeoJSON(%s),%s,%s,%s,%s::jsonb)""",
            (str(route_id), str(run_ids[algorithm]), str(request_id),
             counts[algorithm], float(route.distance_m),
             _estimated_time(graph, ordered), _line_coordinates(graph, ordered.node_ids),
             list(ordered.node_ids), list(ordered.edge_ids), list(ordered.road_ids),
             _jsonable(getattr(route, "metadata", {}) or {})),
        )
    for algorithm in algorithms:
        cur.execute("UPDATE road_network.algorithm_runs SET routes_count=%s WHERE run_id=%s",
                    (counts[algorithm], str(run_ids[algorithm])))
    return {"request_id": str(request_id), "run_ids": {a: str(v) for a, v in run_ids.items()},
            "saved_routes": counts, "duplicates_removed": sum(map(len, routes_by_algorithm.values())) - len(candidates),
            "route_ids": route_ids}
