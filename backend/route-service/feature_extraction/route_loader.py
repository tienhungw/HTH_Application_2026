"""Batch DB access. Sets are used only to fetch records, never to traverse routes."""
from __future__ import annotations
from collections import defaultdict
from dataclasses import dataclass, field
from typing import Any
import math
from .config import FeatureExtractionError

@dataclass(frozen=True)
class RouteData:
    route_id: str
    node_ids: list[int]
    edge_ids: list[int]
    road_ids: list[int]
    route_length_m: float
    target_distance_m: float

@dataclass
class GraphCache:
    """Reusable graph snapshot including edges.geom. Use a fresh instance after any DB geometry update."""
    nodes: dict[int, tuple[float, float]] = field(default_factory=dict)
    edges: dict[int, dict[str, Any]] = field(default_factory=dict)
    degrees: dict[int, int] = field(default_factory=dict)
    graph_version: str | None = None

    def clear(self):
        """Invalidate nodes, edge geometries and physical degrees together."""
        self.nodes.clear()
        self.edges.clear()
        self.degrees.clear()


def _rows_to_routes(rows, require_closed=True):
    result = []
    for rid, nodes, edges, roads, length, target in rows:
        nodes, edges, roads = list(nodes), list(edges), list(roads)
        shape_ok = (len(nodes) >= 4 and nodes[0] == nodes[-1]) if require_closed else len(nodes) >= 2
        if not shape_ok or len(edges) != len(nodes)-1 or len(roads) != len(edges):
            raise FeatureExtractionError(f"Invalid ordered arrays for route {rid}")
        if not all(math.isfinite(float(v)) and float(v) > 0 for v in (length, target)):
            raise FeatureExtractionError(f"Invalid distance for route {rid}")
        result.append(RouteData(str(rid), nodes, edges, roads, float(length), float(target)))
    return result


def load_routes_batch(cursor, *, route_ids=None, request_id=None, require_closed=True):
    if (route_ids is None) == (request_id is None):
        raise ValueError("Provide exactly one of route_ids or request_id")
    sql = """SELECT gr.route_id, gr.node_ids, gr.edge_ids, gr.road_ids,
                    gr.distance_m, rr.target_distance_m
             FROM road_network.generated_routes gr
             JOIN road_network.route_requests rr ON rr.request_id = gr.request_id"""
    if request_id is not None:
        cursor.execute(sql + " WHERE gr.request_id = %s::uuid ORDER BY gr.run_id, gr.route_index, gr.route_id", (str(request_id),))
    else:
        requested = [str(x) for x in route_ids]
        if not requested:
            return []
        if len(requested) != len(set(requested)):
            raise ValueError("route_ids must not contain duplicates")
        cursor.execute(sql + " WHERE gr.route_id = ANY(%s::uuid[])", (requested,))
    routes = _rows_to_routes(cursor.fetchall(), require_closed)
    if route_ids is not None:
        by_id = {r.route_id: r for r in routes}
        missing = [rid for rid in requested if rid not in by_id]
        if missing:
            raise FeatureExtractionError(f"Unknown route_ids: {missing[:5]}")
        return [by_id[rid] for rid in requested]
    return routes


def load_graph_batch(cursor, routes: list[RouteData], *, cache: GraphCache | None = None):
    """Up to 3 queries for all uncached node/edge/degree records across routes."""
    cache = cache if cache is not None else GraphCache()
    node_ids = set(n for r in routes for n in r.node_ids)
    edge_ids = set(e for r in routes for e in r.edge_ids)
    missing_nodes = sorted(node_ids - cache.nodes.keys())
    missing_edges = sorted(edge_ids - cache.edges.keys())
    missing_degrees = sorted(node_ids - cache.degrees.keys())
    if missing_nodes:
        cursor.execute("""SELECT node_id, longitude, latitude FROM road_network.nodes
                          WHERE node_id = ANY(%s)""", (missing_nodes,))
        for n, lon, lat in cursor.fetchall():
            cache.nodes[int(n)] = (float(lon), float(lat))
        if any(n not in cache.nodes for n in missing_nodes):
            raise FeatureExtractionError("Missing node coordinates")
    if missing_edges:
        cursor.execute("""SELECT e.edge_id, e.road_id, e.from_node, e.to_node, e.distance_m,
                                 r.highway, r.foot, r.sidewalk, ST_AsGeoJSON(e.geom)
                          FROM road_network.edges e
                          JOIN road_network.roads r ON r.road_id = e.road_id
                          WHERE e.edge_id = ANY(%s)""", (missing_edges,))
        for eid, road, u, v, length, highway, foot, sidewalk, geo in cursor.fetchall():
            eid = int(eid)
            if eid in cache.edges:
                raise FeatureExtractionError(f"Duplicate edge_id {eid}")
            if length is None or not math.isfinite(float(length)) or float(length) <= 0:
                raise FeatureExtractionError(f"Invalid length for edge {eid}")
            cache.edges[eid] = dict(road_id=int(road), u=int(u), v=int(v), length=float(length),
                                    highway=highway, foot=foot, sidewalk=sidewalk, geometry=geo)
        if any(e not in cache.edges for e in missing_edges):
            raise FeatureExtractionError("Missing edge records")
    if missing_degrees:
        try:
            from gen_road.pedestrian_access import is_running_accessible
        except ImportError as exc:
            raise FeatureExtractionError("gen_road.pedestrian_access is required for physical degree") from exc
        cursor.execute("""SELECT e.from_node, e.to_node, r.highway, r.foot, r.access, r.sidewalk
                          FROM road_network.edges e
                          JOIN road_network.roads r ON r.road_id = e.road_id
                          WHERE e.from_node = ANY(%s) OR e.to_node = ANY(%s)""",
                       (missing_degrees, missing_degrees))
        adj = defaultdict(set)
        for u, v, highway, foot, access, sidewalk in cursor.fetchall():
            u, v = int(u), int(v)
            if u != v and is_running_accessible(highway, foot, access, sidewalk):
                adj[u].add(v)
                adj[v].add(u)
        for n in missing_degrees:
            cache.degrees[n] = len(adj[n])
    return cache

# Backwards-compatible helpers for existing integrations.
def _load_route(cursor, route_id):
    r = load_routes_batch(cursor, route_ids=[route_id])[0]
    return r.route_id, r.node_ids, r.edge_ids, r.road_ids, r.route_length_m, r.target_distance_m

def _load_nodes(cursor, nodes):
    # Compatibility helper loads only node coordinates.
    ids = list(dict.fromkeys(nodes))
    cursor.execute("SELECT node_id, longitude, latitude FROM road_network.nodes WHERE node_id = ANY(%s)", (ids,))
    out = {int(n): (float(lon), float(lat)) for n, lon, lat in cursor.fetchall()}
    if len(out) != len(ids):
        raise FeatureExtractionError("Missing node coordinates")
    return out

def _load_edges(cursor, edge_ids):
    dummy = RouteData("", [], list(edge_ids), [], 1.0, 1.0)
    return load_graph_batch(cursor, [dummy]).edges

def _load_physical_degrees(cursor, nodes):
    dummy = RouteData("", list(nodes), [], [], 1.0, 1.0)
    return load_graph_batch(cursor, [dummy]).degrees
