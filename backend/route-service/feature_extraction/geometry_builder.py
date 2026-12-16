from __future__ import annotations
import json
import math
from typing import Any
from pyproj import CRS, Geod, Transformer
from shapely.geometry import LineString, shape
from .config import FeatureExtractionError

GEOD = Geod(ellps="WGS84")

def _utm_transformer(lon: float, lat: float) -> Transformer:
    if not (-180 <= lon <= 180 and -80 <= lat <= 84):
        raise FeatureExtractionError("Start location is outside supported UTM latitude/longitude")
    zone = min(60, max(1, int((lon + 180) // 6) + 1))
    epsg = (32600 if lat >= 0 else 32700) + zone
    return Transformer.from_crs(CRS.from_epsg(4326), CRS.from_epsg(epsg), always_xy=True)


def _geometry(raw: Any) -> LineString:
    if isinstance(raw, (dict, list)):
        obj = shape(raw)
    elif isinstance(raw, str):
        obj = shape(json.loads(raw))
    else:
        raise FeatureExtractionError("Edge geometry missing or unsupported; expected GeoJSON")
    if not isinstance(obj, LineString) or obj.is_empty or len(obj.coords) < 2:
        raise FeatureExtractionError("Each edge requires a nonempty LineString; MultiLineString is not assumed ordered")
    if not all(math.isfinite(v) for xy in obj.coords for v in xy[:2]):
        raise FeatureExtractionError("Nonfinite edge coordinates")
    return obj


def _geod_m(a: tuple[float, float], b: tuple[float, float]) -> float:
    return GEOD.inv(a[0], a[1], b[0], b[1])[2]


def _orient_edge(raw: Any, start_lonlat: tuple[float, float], end_lonlat: tuple[float, float],
                 tol_m: float) -> LineString:
    line = _geometry(raw)
    first, last = tuple(line.coords[0][:2]), tuple(line.coords[-1][:2])
    forward = max(_geod_m(first, start_lonlat), _geod_m(last, end_lonlat))
    reverse = max(_geod_m(last, start_lonlat), _geod_m(first, end_lonlat))
    if min(forward, reverse) > tol_m:
        raise FeatureExtractionError(
            "road_network.edges.geom does not match this edge's endpoints. "
            "Check preprocessing, SRID=4326 and edge geometry orientation/coverage."
        )
    if reverse < forward:
        return LineString(list(line.coords)[::-1])
    return line




def build_ordered_geometry(*, node_ids, edge_ids, road_ids, nodes, edge_records, route_length_m, config,
                           require_closed: bool = True):
    """Reconstruct ordered metric route; do not deduplicate/reorder edge traversal.

    require_closed=False: open one-way route, the closure check is skipped.
    """
    from shapely.ops import transform
    from shapely.geometry import Point
    start_lonlat = nodes[node_ids[0]]
    transformer = _utm_transformer(*start_lonlat)
    metric_lines = []
    ordered_lengths = []
    ordered_records = []
    coords = []
    previous_end = None
    for i, eid in enumerate(edge_ids):
        if eid not in edge_records:
            raise FeatureExtractionError(f"Missing edge_id={eid}")
        record = edge_records[eid]
        u, v = node_ids[i], node_ids[i + 1]
        if (road_ids[i] != record["road_id"] or
                (u, v) not in ((record["u"], record["v"]), (record["v"], record["u"]))):
            raise FeatureExtractionError(f"Step {i}: edge_id/road_id/endpoints mismatch")
        directed = _orient_edge(record["geometry"], nodes[u], nodes[v], config.endpoint_tolerance_m)
        line = transform(transformer.transform, directed)
        if line.length <= 0:
            raise FeatureExtractionError(f"Step {i}: zero-length geometry")
        first, last = tuple(line.coords[0][:2]), tuple(line.coords[-1][:2])
        if previous_end is not None and math.dist(previous_end, first) > config.endpoint_tolerance_m * 2:
            raise FeatureExtractionError(f"Step {i}: discontinuous edge geometry")
        previous_end = last
        metric_lines.append(line)
        ordered_lengths.append(float(record["length"]))
        ordered_records.append(record)
        coords.extend(tuple(c[:2]) for c in (list(line.coords) if i == 0 else list(line.coords)[1:]))
    if require_closed:
        if math.dist(coords[0], coords[-1]) > config.closure_tolerance_m:
            raise FeatureExtractionError("Edge geometry does not close")
        coords[-1] = coords[0]
    total_db = sum(ordered_lengths)
    if abs(total_db - route_length_m) / route_length_m > config.max_length_discrepancy_ratio:
        raise FeatureExtractionError("Stored route length differs from summed ordered edge lengths")
    geom_length = sum(line.length for line in metric_lines)
    if abs(geom_length - total_db) / total_db > config.max_length_discrepancy_ratio:
        raise FeatureExtractionError("Geometry length differs from DB edge lengths; check road_network.edges.geom")
    return {
        "route_line": LineString(coords), "metric_lines": metric_lines,
        "start_xy": Point(*transformer.transform(*start_lonlat)),
        "geometry_length_m": geom_length, "db_edge_length_sum_m": total_db,
        "ordered_lengths": ordered_lengths, "ordered_records": ordered_records,
        "projection": transformer.target_crs.to_string(),
    }
