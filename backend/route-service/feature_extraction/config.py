from __future__ import annotations
from dataclasses import dataclass, asdict
import hashlib
import json
import math
FEATURE_VERSION = "route_features_v3"

FEATURE_NAMES = (
    "route_length_m", "distance_error_ratio", "distance_signed_error_ratio", "estimated_time_sec", "enclosed_area_m2", "circularity",
    "mean_radius_m", "max_radius_m", "turn_density_per_km", "total_abs_turn_deg",
    "intersection_density_per_km", "mean_edge_length_m", "short_edge_length_ratio", "dedicated_path_ratio",
    "major_road_ratio", "residential_road_ratio", "sidewalk_known_ratio",
)
MAJOR_HIGHWAYS = frozenset({
    "primary", "secondary", "tertiary", "primary_link", "secondary_link", "tertiary_link"
})
DEDICATED_HIGHWAYS = frozenset({"footway", "pedestrian"})
PATH_FOOT_ALLOWED = frozenset({"yes", "designated", "official"})


class FeatureExtractionError(ValueError):
    """Input graph/DB route data cannot be trusted for extraction."""


@dataclass(frozen=True)
class FeatureConfig:
    sample_step_m: float = 10.0
    assumed_pace_sec_per_km: float = 420.0
    short_edge_threshold_m: float = 30.0
    turn_threshold_deg: float = 30.0
    turn_arm_m: float = 12.0
    endpoint_tolerance_m: float = 3.0
    closure_tolerance_m: float = 3.0
    max_length_discrepancy_ratio: float = 0.10
    turn_simplify_tolerance_m: float = 2.0
    # True: self-crossing polygon features -> None; other features remain available.
    # False: raise FeatureExtractionError instead.
    allow_invalid_area: bool = True

    def __post_init__(self):
        if not math.isfinite(self.assumed_pace_sec_per_km) or self.assumed_pace_sec_per_km <= 0:
            raise ValueError("Invalid assumed pace")
        if not math.isfinite(self.short_edge_threshold_m) or self.short_edge_threshold_m <= 0:
            raise ValueError("Invalid short edge threshold")
        if self.sample_step_m <= 0 or self.turn_arm_m <= 0:
            raise ValueError("sample_step_m and turn_arm_m must be positive")
        if not 0 < self.turn_threshold_deg < 180:
            raise ValueError("turn_threshold_deg must be between 0 and 180")
        if self.endpoint_tolerance_m < 0 or self.closure_tolerance_m < 0:
            raise ValueError("geometry tolerances must be nonnegative")
        if self.max_length_discrepancy_ratio < 0:
            raise ValueError("max_length_discrepancy_ratio must be nonnegative")




def config_snapshot(config: FeatureConfig) -> dict:
    return asdict(config)

def config_hash(config: FeatureConfig) -> str:
    payload = json.dumps(config_snapshot(config), sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()
