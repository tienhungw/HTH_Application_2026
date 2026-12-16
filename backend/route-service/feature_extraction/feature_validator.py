"""Validate route inputs and extracted feature vector."""
from __future__ import annotations
import math
from typing import Any
from .config import FEATURE_NAMES, FeatureExtractionError

def validate_route_inputs(*, node_ids, edge_ids, road_ids, route_length_m, target_distance_m, nodes, edge_records, physical_degrees,
                          require_closed: bool = True) -> None:
    shape_ok = (len(node_ids) >= 4 and node_ids[0] == node_ids[-1]) if require_closed else len(node_ids) >= 2
    if not shape_ok or len(edge_ids) != len(node_ids) - 1 or len(road_ids) != len(edge_ids):
        raise FeatureExtractionError("Invalid ordered route arrays")
    if not all(math.isfinite(float(v)) and float(v) > 0 for v in (route_length_m, target_distance_m)):
        raise FeatureExtractionError("Nonpositive or nonfinite route or target length")
    if any(n not in nodes or n not in physical_degrees for n in node_ids):
        raise FeatureExtractionError("Missing route node coordinates or physical degrees")
    if any(eid not in edge_records for eid in edge_ids):
        raise FeatureExtractionError("Missing ordered edge record")

def validate_features(features: dict[str, Any]) -> dict[str, Any]:
    missing = [name for name in FEATURE_NAMES if name not in features]
    invalid = [name for name, value in features.items() if name in FEATURE_NAMES and value is not None and (not isinstance(value, (int, float)) or not math.isfinite(value))]
    out_of_range = [name for name in ("dedicated_path_ratio", "major_road_ratio", "residential_road_ratio", "short_edge_length_ratio", "sidewalk_known_ratio") if name in features and features[name] is not None and not 0 <= features[name] <= 1 + 1e-9]
    nullable = [name for name in ("enclosed_area_m2", "circularity") if features.get(name) is None]
    nonnegative = [name for name in ("estimated_time_sec", "mean_edge_length_m", "total_abs_turn_deg")
                   if name in features and features[name] is not None and features[name] < 0]
    valid = not (missing or invalid or out_of_range or nonnegative)
    return {"valid": valid, "missing": missing, "invalid": invalid, "out_of_range": out_of_range, "negative_values": nonnegative, "nullable_geometry_features": nullable}
