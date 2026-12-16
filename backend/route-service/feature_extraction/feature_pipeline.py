"""Orchestrate extraction of 17 features from ordered persisted routes."""
from __future__ import annotations
from typing import Any
from .config import FeatureConfig, FeatureExtractionError, FEATURE_NAMES, MAJOR_HIGHWAYS, PATH_FOOT_ALLOWED, FEATURE_VERSION, config_snapshot, config_hash
from .route_loader import load_routes_batch, load_graph_batch, GraphCache
from .geometry_builder import build_ordered_geometry
from .distance_features import compute_distance_features
from .geometry_features import compute_geometry_features
from .network_features import compute_network_features
from .road_features import compute_road_features
from .feature_validator import validate_route_inputs, validate_features

# Only meaningful for closed loops; None for open one-way routes.
LOOP_ONLY_FEATURES = ("enclosed_area_m2", "circularity", "mean_radius_m", "max_radius_m")

def compute_features(*, node_ids: list[int], edge_ids: list[int], road_ids: list[int],
                     route_length_m: float, target_distance_m: float,
                     nodes: dict[int, tuple[float, float]], edge_records: dict[int, dict[str, Any]],
                     physical_degrees: dict[int, int],
                     config: FeatureConfig = FeatureConfig(),
                     require_closed: bool = True) -> tuple[dict[str, float | None], dict[str, Any]]:
    """require_closed=False: open one-way route; loop-only features are None."""
    validate_route_inputs(node_ids=node_ids, edge_ids=edge_ids, road_ids=road_ids,
        route_length_m=route_length_m, target_distance_m=target_distance_m,
        nodes=nodes, edge_records=edge_records, physical_degrees=physical_degrees,
        require_closed=require_closed)
    built = build_ordered_geometry(node_ids=node_ids, edge_ids=edge_ids, road_ids=road_ids,
        nodes=nodes, edge_records=edge_records, route_length_m=route_length_m, config=config,
        require_closed=require_closed)
    geom_features, geom_diagnostics = compute_geometry_features(
        built["route_line"], built["metric_lines"], built["start_xy"],
        built["geometry_length_m"], route_length_m, config)
    net_features, intersections = compute_network_features(node_ids, physical_degrees, route_length_m,
        built["ordered_lengths"], short_edge_threshold_m=config.short_edge_threshold_m)
    features = {}
    features.update(compute_distance_features(route_length_m, target_distance_m,
        assumed_pace_sec_per_km=config.assumed_pace_sec_per_km))
    features.update(geom_features)
    features.update(net_features)
    features.update(compute_road_features(built["ordered_records"], built["ordered_lengths"]))
    if not require_closed:
        features.update(dict.fromkeys(LOOP_ONLY_FEATURES))
    features = {name: features[name] for name in FEATURE_NAMES}
    validation = validate_features(features)
    if not validation["valid"]:
        raise FeatureExtractionError(f"Invalid feature vector: {validation}")
    diagnostics = {**geom_diagnostics, "intersection_count": intersections,
        "edge_steps": len(edge_ids), "db_edge_length_sum_m": built["db_edge_length_sum_m"],
        "geometry_length_m": built["geometry_length_m"], "feature_version": FEATURE_VERSION, "config_hash": config_hash(config),
        "geometry_source": "road_network.edges.geom",
        "estimated_time_source": "assumed_constant_pace",
        "short_edge_comparison": "<",
        "sidewalk_known_excludes": ["NULL", "empty", "unknown"],
        "geometry_source_detail": "ordered edge-level LineStrings, endpoint-validated and oriented per traversal",
        "projection": built["projection"], "major_highways": sorted(MAJOR_HIGHWAYS),
        "dedicated_path_foot_values": sorted(PATH_FOOT_ALLOWED), "validation": validation}
    return features, diagnostics

def extract_routes_features(db: Any, route_ids: list[str] | None = None, *,
                            request_id: str | None = None,
                            config: FeatureConfig = FeatureConfig(),
                            cache: GraphCache | None = None,
                            persist: bool = False,
                            require_closed: bool = True) -> list[dict[str, Any]]:
    """Batch extraction: one query for routes, up to three for uncached graph data.

    Database writes are opt-in and atomic with the read transaction if supported
    by the provided connection context manager. A cache is safe only for a stable
    graph snapshot; clear it whenever graph data changes.
    """
    # A new cache is the default for each pipeline run: never silently reuse stale edge geometries.
    # A caller-provided cache remains opt-in and must be invalidated after DB updates.
    cache = cache if cache is not None else GraphCache()
    with db.connection() as conn:
        with conn.cursor() as cur:
            routes = load_routes_batch(cur, route_ids=route_ids, request_id=request_id,
                                       require_closed=require_closed)
            shared = load_graph_batch(cur, routes, cache=cache)
            results = []
            for route in routes:
                features, diagnostics = compute_features(
                    node_ids=route.node_ids, edge_ids=route.edge_ids,
                    road_ids=route.road_ids, route_length_m=route.route_length_m,
                    target_distance_m=route.target_distance_m,
                    nodes=shared.nodes, edge_records=shared.edges,
                    physical_degrees=shared.degrees, config=config,
                    require_closed=require_closed)
                results.append({
                    "route_id": route.route_id,
                    "feature_version": FEATURE_VERSION,
                    "config_hash": config_hash(config),
                    "extraction_config": config_snapshot(config),
                    "features": features, "diagnostics": diagnostics,
                })
            if persist and results:
                from .feature_persistence import save_feature_results
                save_feature_results(cur, results)
    return results


def extract_route_features(db: Any, route_id: str, *,
                           config: FeatureConfig = FeatureConfig(),
                           cache: GraphCache | None = None,
                           persist: bool = False,
                           require_closed: bool = True) -> dict[str, Any]:
    return extract_routes_features(db, route_ids=[route_id], config=config,
                                  cache=cache, persist=persist, require_closed=require_closed)[0]


def extract_request_features(db: Any, request_id: str, *,
                             config: FeatureConfig = FeatureConfig(),
                             cache: GraphCache | None = None,
                             persist: bool = False,
                             require_closed: bool = True) -> list[dict[str, Any]]:
    return extract_routes_features(db, request_id=request_id, config=config,
                                  cache=cache, persist=persist, require_closed=require_closed)
