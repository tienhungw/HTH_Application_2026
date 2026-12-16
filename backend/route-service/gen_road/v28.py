"""Lớp tích hợp v28-Lite: chạy A1/A2 (lõi tìm kiếm v27 không đổi) với pool lớn hơn rồi chọn tập route.

  run_with_policy(algorithm, graph, start, params, policy="v27")  -> như v27
  run_with_policy(..., policy="v28")                               -> pool + chọn tập đa dạng

Với "v28", số route trả về vẫn tối đa params.config.max_routes; thuật toán tìm tới
GenerationPolicy.candidate_pool_size ứng viên trong cùng time_limit_s. Vì max_routes chỉ là điều kiện
dừng của A1/A2, các ứng viên đầu tiên của pool chính là các route v27 (khi không chạm timeout).
"""
from __future__ import annotations

from dataclasses import dataclass, replace

from . import algo_1, algo_2
from .config import POLICIES, GenerationPolicy
from .diverse_selection import select_diverse
from .route_comfort import project_local, route_comfort_metrics
from .route_diversity import kept_lengths, route_segments, same_loop_key

ALGORITHM_VERSIONS = {"v27": {"A1": "A1V27", "A2": "A2V27"}, "v28": {"A1": "A1V28", "A2": "A2V28"}}


@dataclass
class _Candidate:
    route: object
    score: float
    core: dict
    loop: frozenset
    comfort: dict


def search_policy_for(algorithm, policy: GenerationPolicy | None):
    """SearchPolicy của nấc 4 cho thuật toán, hoặc None nếu tắt hết."""
    if policy is None:
        return None
    from .search_policy import SearchPolicy
    sp = SearchPolicy(reuse_penalty=policy.a1_reuse_penalty if algorithm == "A1" else policy.a2_reuse_penalty,
                      junction_penalty_m=policy.junction_penalty_m,
                      waypoint_novelty=policy.a1_waypoint_novelty if algorithm == "A1" else 0.0)
    return sp if sp.active else None


def _run_core(algorithm, graph, start, params, stop_after_first_route=False, search=None):
    if algorithm == "A2":
        kw = {} if search is None else {"search": search}
        return algo_2.run(graph, start, params.d_min, params.d_max, params,
                          stop_after_first_route=stop_after_first_route, **kw)
    if algorithm == "A1":
        if stop_after_first_route:
            raise ValueError("--stop-after-first-route is supported only for A2")
        kw = {} if search is None else {"search": search}
        return algo_1.run(graph, start, params.d_min, params.d_max, params, **kw)
    raise ValueError(f"Unsupported algorithm: {algorithm}")


def route_score(route, comfort, params, policy: GenerationPolicy) -> float:
    """Điểm xếp hạng ứng viên, càng nhỏ càng tốt."""
    allowed = max(params.d_target * params.tolerance, 1e-9)
    distance_term = abs(route.distance_m - params.d_target) / allowed
    short = comfort.get("real_short_turn_pairs_per_km") or 0.0
    return (distance_term
            + policy.short_turn_weight * short / policy.short_turn_norm_per_km
            + policy.minor_road_weight * comfort.get("minor_road_ratio", 0.0))


def build_candidate(route, graph, params, policy: GenerationPolicy) -> _Candidate:
    segs = route_segments(route, graph)
    xy = project_local([graph.point(n) for n in route.nodes])
    steps = [(graph.graph[u][v].get("highway"), graph.length(u, v)) for u, v in route.edges]
    comfort = route_comfort_metrics(xy, route.distance_m, steps, policy.minor_highways)
    return _Candidate(route, route_score(route, comfort, params, policy),
                      kept_lengths(segs, policy.core_trim_m), same_loop_key(segs), comfort)


def select_joint(pools: dict, graph, params, policy: GenerationPolicy):
    """Chọn CHUNG từ pool của một hay nhiều thuật toán. pools = {"A1": [Route], "A2": [Route]}.

    Trả ({thuật toán: [Route]} theo thứ tự được chọn, info). Tổng số route <= params.config.max_routes.
    Ứng viên xếp theo thứ tự pools (A1 trước A2) rồi thứ tự tìm thấy, nên kết quả xác định.
    Mỗi route được chọn ghi metadata["generation_policy"] (selected_order = thứ tự chọn trên cả tập).
    """
    owners, candidates = [], []
    for algorithm, pool in pools.items():
        for route in pool:
            owners.append(algorithm)
            candidates.append(build_candidate(route, graph, params, policy))
    chosen, info = select_diverse(candidates, max_routes=params.config.max_routes,
                                  thresholds=policy.overlap_thresholds, min_routes=policy.min_routes)
    out = {algorithm: [] for algorithm in pools}
    sizes = {algorithm: len(pool) for algorithm, pool in pools.items()}
    for rank, sel in enumerate(chosen, 1):
        cand, algorithm = candidates[sel.index], owners[sel.index]
        route = cand.route
        route.metadata["generation_policy"] = {
            "version": policy.version, "joint": len(pools) > 1, "pool_sizes": sizes,
            "pool_size": info["pool_size"], "pool_unique": info["pool_unique"],
            "selected_order": rank, "overlap_threshold": sel.threshold, "diversity_relaxed": sel.relaxed,
            "max_core_overlap_with_earlier": round(sel.max_overlap, 4),
            "score": round(cand.score, 4), **cand.comfort,
        }
        route.algorithm = ALGORITHM_VERSIONS["v28"].get(algorithm, algorithm)
        out[algorithm].append(route)
    return out, info


def select_routes(pool, graph, params, policy: GenerationPolicy, algorithm: str = ""):
    """Chọn route từ pool của MỘT thuật toán."""
    out, info = select_joint({algorithm or "?": pool}, graph, params, policy)
    return out[algorithm or "?"], info


def pool_params(params, policy: GenerationPolicy):
    size = max(policy.candidate_pool_size, params.config.max_routes)
    return replace(params, config=replace(params.config, max_routes=size))


def run_with_policy(algorithm, graph, start, params, policy="v27", *,
                    generation_policy: GenerationPolicy | None = None,
                    stop_after_first_route: bool = False):
    """Trả (routes, counters).

    policy="v27": đúng như v27. "v28": pool + chọn riêng trong thuật toán này.
    "v28-pool": trả nguyên pool chưa chọn (dùng nội bộ cho generate_route_set / chạy song song).
    """
    if policy not in POLICIES + ("v28-pool",):
        raise ValueError(f"policy must be one of {POLICIES}: {policy!r}")
    if policy == "v27" or stop_after_first_route:
        return _run_core(algorithm, graph, start, params, stop_after_first_route)
    gp = generation_policy or GenerationPolicy()
    pool, counters = _run_core(algorithm, graph, start, pool_params(params, gp),
                               search=search_policy_for(algorithm, gp))
    if policy == "v28-pool":
        return pool, counters
    routes, _ = select_routes(pool, graph, params, gp, algorithm)
    return routes, counters


def generate_route_set(raw_graph, start, params, policy="v27", *, algorithms=("A1", "A2"),
                       generation_policy: GenerationPolicy | None = None, parallel: bool = False):
    """Sinh route cho một request bằng nhiều thuật toán.

    Trả (routes_by_algorithm, counters_by_algorithm, seconds_by_algorithm) — đúng dạng persist_generation cần.
    v27: mỗi thuật toán trả tối đa max_routes (như cũ). v28: tìm pool cho từng thuật toán rồi chọn CHUNG,
    tổng tối đa max_routes route; thứ tự chọn nằm ở metadata["generation_policy"]["selected_order"].
    """
    import time
    from .graph_core import RoadGraph
    if policy not in POLICIES:
        raise ValueError(f"policy must be one of {POLICIES}: {policy!r}")
    algorithms = tuple(algorithms)
    gp = generation_policy or GenerationPolicy()
    inner = "v27" if policy == "v27" else "v28-pool"
    routes_by, counters_by, seconds_by = {}, {}, {}
    if parallel and len(algorithms) > 1:
        from .parallel_runner import run_parallel
        results = run_parallel(raw_graph, start, params, algorithms, policy=inner, generation_policy=gp)
        for algorithm in algorithms:
            routes_by[algorithm], counters_by[algorithm], seconds_by[algorithm] = results[algorithm]
    else:
        for algorithm in algorithms:
            t0 = time.monotonic()
            routes_by[algorithm], counters_by[algorithm] = run_with_policy(
                algorithm, RoadGraph(raw_graph), start, params, inner, generation_policy=gp)
            seconds_by[algorithm] = time.monotonic() - t0
    if policy == "v28":
        routes_by, _ = select_joint(routes_by, RoadGraph(raw_graph), params, gp)
    return routes_by, counters_by, seconds_by
