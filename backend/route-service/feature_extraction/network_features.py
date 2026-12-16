from __future__ import annotations

def compute_network_features(node_ids: list[int], physical_degrees: dict[int, int], route_length_m: float,
                             ordered_lengths: list[float], *, short_edge_threshold_m: float = 30.0):
    intersections = sum(physical_degrees.get(n, 0) >= 3 for n in set(node_ids[:-1]))
    if not ordered_lengths or sum(ordered_lengths) <= 0:
        raise ValueError("Invalid ordered edge lengths")
    total = sum(ordered_lengths)
    return {"intersection_density_per_km": intersections / (route_length_m / 1000),
            "mean_edge_length_m": total / len(ordered_lengths),
            "short_edge_length_ratio": sum(x for x in ordered_lengths if x < short_edge_threshold_m) / total}, intersections
