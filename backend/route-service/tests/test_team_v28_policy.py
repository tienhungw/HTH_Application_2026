"""Tích hợp v28: policy v27 không đổi kết quả; policy v28 chọn từ pool và giữ ràng buộc route.

Chạy: python -m pytest tests/test_v28_policy.py -q
"""
import json
import sys
from dataclasses import replace
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from benchmarks import synthetic_graph  # noqa: E402
from gen_road import algo_1, algo_2  # noqa: E402
from gen_road.config import GenerationPolicy, RouteParams  # noqa: E402
from gen_road.graph_core import RoadGraph  # noqa: E402
from gen_road.route_diversity import kept_lengths, overlap, route_segments, same_loop_key  # noqa: E402
from gen_road.start_selector import select_start  # noqa: E402
from gen_road.v28 import run_with_policy  # noqa: E402
from gen_road.validation import validate_route  # noqa: E402

LAT, LON = 20.97, 105.77


def _setup(distance=3000, max_routes=5):
    params = RouteParams(distance, 0.1)
    params = replace(params, config=replace(params.config, max_routes=max_routes, time_limit_s=1000))
    full = synthetic_graph.build(half_size_m=2500, seed=5)
    raw = synthetic_graph.crop(full, LAT, LON, params.effective_r_search)
    start = select_start(RoadGraph(raw), LAT, LON).node
    return raw, start, params


def test_policy_v27_is_unchanged():
    raw, start, params = _setup()
    for name, mod in (("A1", algo_1), ("A2", algo_2)):
        base, _ = mod.run(RoadGraph(raw), start, params.d_min, params.d_max, params)
        same, _ = run_with_policy(name, RoadGraph(raw), start, params, "v27")
        assert [r.nodes for r in same] == [r.nodes for r in base]
        assert all("generation_policy" not in r.metadata for r in same)


def test_policy_v28_selects_valid_diverse_subset_of_pool():
    raw, start, params = _setup()
    gp = GenerationPolicy(candidate_pool_size=12)
    gp0 = replace(gp, a1_reuse_penalty=0.0, a2_reuse_penalty=0.0, junction_penalty_m=0.0, a1_waypoint_novelty=0.0)
    for name, mod in (("A1", algo_1), ("A2", algo_2)):
        graph = RoadGraph(raw)
        # Không can thiệp tìm kiếm: pool bắt đầu bằng đúng các route v27 (max_routes chỉ là điều kiện dừng)
        pool0, _ = run_with_policy(name, RoadGraph(raw), start, params, "v28-pool", generation_policy=gp0)
        v27, _ = mod.run(RoadGraph(raw), start, params.d_min, params.d_max, params)
        assert [r.nodes for r in pool0[:len(v27)]] == [r.nodes for r in v27]
        # Pool thật của cấu hình đang dùng (có thể bật nấc 4)
        pool, _ = run_with_policy(name, RoadGraph(raw), start, params, "v28-pool", generation_policy=gp)
        routes, _ = run_with_policy(name, graph, start, params, "v28", generation_policy=gp)
        assert 1 <= len(routes) <= params.config.max_routes
        pool_nodes = [r.nodes for r in pool]
        loops = set()
        for rank, r in enumerate(routes, 1):
            assert r.nodes in pool_nodes
            assert validate_route(r, graph, start, params.d_min, params.d_max)[0]
            meta = r.metadata["generation_policy"]
            assert meta["selected_order"] == rank and meta["version"] == gp.version
            json.dumps(r.metadata, allow_nan=False)            # ghi được vào cột jsonb
            key = same_loop_key(route_segments(r, graph))
            assert key not in loops
            loops.add(key)
        cores = [kept_lengths(route_segments(r, graph), gp.core_trim_m) for r in routes]
        for i, r in enumerate(routes):
            meta = r.metadata["generation_policy"]
            if meta["diversity_relaxed"]:
                continue
            for j in range(i):
                assert overlap(cores[i], cores[j]) <= meta["overlap_threshold"] + 1e-9


def test_policy_v28_is_deterministic():
    raw, start, params = _setup()
    a, _ = run_with_policy("A2", RoadGraph(raw), start, params, "v28")
    b, _ = run_with_policy("A2", RoadGraph(raw), start, params, "v28")
    assert [r.nodes for r in a] == [r.nodes for r in b]


def test_joint_route_set_v28():
    from gen_road.parallel_runner import shutdown_pool
    from gen_road.v28 import generate_route_set
    raw, start, params = _setup(max_routes=6)
    gp = GenerationPolicy(candidate_pool_size=10)
    seq = generate_route_set(raw, start, params, "v28", generation_policy=gp)
    try:
        par = generate_route_set(raw, start, params, "v28", generation_policy=gp, parallel=True)
    finally:
        shutdown_pool()
    graph = RoadGraph(raw)
    for routes_by, counters_by, seconds_by in (seq, par):
        assert set(routes_by) == set(counters_by) == set(seconds_by) == {"A1", "A2"}
        routes = [r for rs in routes_by.values() for r in rs]
        assert 1 <= len(routes) <= params.config.max_routes          # tổng, không phải mỗi thuật toán
        orders = sorted(r.metadata["generation_policy"]["selected_order"] for r in routes)
        assert orders == list(range(1, len(routes) + 1))
        assert all(r.metadata["generation_policy"]["joint"] for r in routes)
        assert all(validate_route(r, graph, start, params.d_min, params.d_max)[0] for r in routes)
        assert len({same_loop_key(route_segments(r, graph)) for r in routes}) == len(routes)
        assert {r.algorithm for r in routes_by["A1"]} <= {"A1V28"}
        assert {r.algorithm for r in routes_by["A2"]} <= {"A2V28"}
    key = lambda res: {a: [r.nodes for r in rs] for a, rs in res[0].items()}  # noqa: E731
    assert key(seq) == key(par)


def test_route_set_v27_matches_separate_runs():
    from gen_road.v28 import generate_route_set
    raw, start, params = _setup()
    routes_by, _, _ = generate_route_set(raw, start, params, "v27")
    for name, mod in (("A1", algo_1), ("A2", algo_2)):
        base, _ = mod.run(RoadGraph(raw), start, params.d_min, params.d_max, params)
        assert [r.nodes for r in routes_by[name]] == [r.nodes for r in base]
