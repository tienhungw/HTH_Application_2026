from __future__ import annotations

def compute_distance_features(route_length_m: float, target_distance_m: float, *, assumed_pace_sec_per_km: float = 420.0) -> dict[str, float]:
    signed = (route_length_m - target_distance_m) / target_distance_m
    return {"route_length_m": float(route_length_m), "distance_error_ratio": abs(signed),
            "distance_signed_error_ratio": signed,
            "estimated_time_sec": route_length_m / 1000 * assumed_pace_sec_per_km}
