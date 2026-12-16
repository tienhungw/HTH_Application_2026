"""Command-line smoke runner for local loop-route generation."""
import argparse
import time
from dataclasses import replace

from gen_road.start_selector import select_start
from .config import DBConfig, RouteParams
from .graph_core import RoadGraph
from .load_graph import load_subgraph_cached
from .route_generator import generate_routes
from .v28 import ALGORITHM_VERSIONS, generate_route_set


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate loop routes from a PostGIS road graph")
    parser.add_argument("--lat", type=float, required=True, help="start latitude")
    parser.add_argument("--lon", type=float, required=True, help="start longitude")
    parser.add_argument("--distance", type=float, default=5000.0, help="target distance in metres")
    parser.add_argument("--tolerance", type=float, default=0.2)
    parser.add_argument("--algorithm", choices=("A1", "A2", "BOTH"), default="BOTH")
    parser.add_argument("--stop-after-first-route", action="store_true",
                        help="A2 only: stop immediately after first validated route")
    parser.add_argument("--max-routes", type=int, default=10,
                        help="maximum number of valid routes per algorithm (default: 10)")
    parser.add_argument("--time-limit", type=float, default=None,
                        help="search time budget in seconds (default: 10)")
    parser.add_argument("--save-db", action="store_true",
                        help="verify, deduplicate and persist routes to PostgreSQL")
    parser.add_argument("--source", choices=("SYNTHETIC", "MANUAL"), default="SYNTHETIC",
                        help="with --save-db: request_source written to route_requests. "
                             "SYNTHETIC = dataset batch (default, used by 03A.2); "
                             "MANUAL = ad-hoc/test runs (excluded from 03A.2)")
    parser.add_argument("--policy", choices=("v27", "v28"), default="v27",
                        help="v27 (default): unchanged. v28: search a larger candidate pool, then select a "
                             "diverse, low-fragmentation set; with BOTH the set is selected jointly from "
                             "A1 and A2 and --max-routes is the TOTAL number of routes")
    parser.add_argument("--mode", choices=("sequential", "parallel"), default="sequential",
                        help="BOTH only: run A1 then A2 (sequential, default) or A1 and A2 "
                             "at the same time in 2 processes (parallel); each algorithm "
                             "keeps its own --time-limit")
    args = parser.parse_args()
    if args.max_routes < 1:
        parser.error("--max-routes must be >= 1")
    if args.time_limit is not None and args.time_limit <= 0:
        parser.error("--time-limit must be > 0")
    if args.stop_after_first_route and args.max_routes != 1:
        parser.error("--stop-after-first-route conflicts with --max-routes > 1")
    if args.stop_after_first_route and args.algorithm != "A2":
        parser.error("--stop-after-first-route requires --algorithm A2")
    params = RouteParams(args.distance, args.tolerance)
    params = replace(params, config=replace(params.config,
                     max_routes=args.max_routes,
                     time_limit_s=args.time_limit if args.time_limit is not None else params.config.time_limit_s))
    cfg = DBConfig.from_env()
    key = (cfg.user, cfg.password, cfg.host, cfg.port, cfg.database)
    raw = load_subgraph_cached(key, args.lat, args.lon, params.effective_r_search)
    graph = RoadGraph(raw)
    if not graph.graph.nodes:
        raise RuntimeError("No graph nodes found near the supplied start coordinates")
    # start = min(graph.nodes, key=lambda n: (graph.point(n)[0] - args.lat) ** 2 + (graph.point(n)[1] - args.lon) ** 2)
    sel = select_start(graph, args.lat, args.lon)
    start = sel.node
    print(f"start_node={start} snap_m={sel.distance_m:.1f} qualified={sel.qualified} ({sel.reason})")
    algorithms = ("A1", "A2") if args.algorithm == "BOTH" else (args.algorithm,)
    mode = args.mode if len(algorithms) > 1 else "sequential"
    total_routes = 0
    routes_by_algorithm = {}
    counters_by_algorithm = {}
    seconds_by_algorithm = {}
    generation_began = time.monotonic()
    if args.policy == "v28" and len(algorithms) > 1:
        # v28 với cả hai thuật toán: tìm pool cho từng thuật toán rồi chọn CHUNG (tổng <= --max-routes).
        routes_by_algorithm, counters_by_algorithm, seconds_by_algorithm = generate_route_set(
            raw, start, params, "v28", algorithms=algorithms, parallel=(mode == "parallel"))
    elif mode == "parallel":
        from .parallel_runner import run_parallel
        results = run_parallel(raw, start, params, algorithms,
                               stop_after_first_route=args.stop_after_first_route, policy=args.policy)
        for algorithm in algorithms:
            routes, counters, seconds = results[algorithm]
            routes_by_algorithm[algorithm] = routes
            counters_by_algorithm[algorithm] = counters
            seconds_by_algorithm[algorithm] = seconds
    else:
        for algorithm in algorithms:
            t0 = time.monotonic()
            routes, counters = generate_routes(
                start, args.lat, args.lon, algorithm, params, cfg,
                stop_after_first_route=args.stop_after_first_route, policy=args.policy,
            )
            seconds_by_algorithm[algorithm] = time.monotonic() - t0
            routes_by_algorithm[algorithm] = routes
            counters_by_algorithm[algorithm] = counters
    generation_wall_s = time.monotonic() - generation_began
    for algorithm in algorithms:
        routes = routes_by_algorithm[algorithm]
        counters = counters_by_algorithm[algorithm]
        total_routes += len(routes)
        print(f"algorithm={algorithm} start_node={start} routes={len(routes)}/{args.max_routes}")
        for index, route in enumerate(routes, 1):
            found = route.metadata.get("found_at_s")
            found_text = f" found_at_s={found:.3f}" if found is not None else ""
            gp = route.metadata.get("generation_policy")
            policy_text = (f" order={gp['selected_order']} theta={gp['overlap_threshold']}"
                           f" overlap={gp['max_core_overlap_with_earlier']:.2f}"
                           f" short_real_per_km={gp['real_short_turn_pairs_per_km']}"
                           f"{' RELAXED' if gp['diversity_relaxed'] else ''}") if gp else ""
            print(f"[{algorithm}] route[{index}] distance_m={route.distance_m:.2f} "
                  f"nodes={len(route.nodes)}{found_text}{policy_text}")
        if routes:
            times = [r.metadata.get("found_at_s") for r in routes]
            if all(t is not None for t in times):
                times = sorted(times)   # v28 sắp lại route theo thứ tự chọn, không theo thứ tự tìm thấy
            if times[0] is not None:
                second = f"{times[1]:.3f}" if len(times) > 1 and times[1] is not None else "none"
                print(f"[{algorithm}] first_route_s={times[0]:.3f} second_route_s={second}")
        else:
            print(f"[{algorithm}] first_route_s=none second_route_s=none")
        print(f"[{algorithm}] counters:", counters)
        print(f"[{algorithm}] wall_s={seconds_by_algorithm[algorithm]:.3f}")
    print(f"generation mode={mode} wall_s={generation_wall_s:.3f} policy={args.policy}")
    if args.save_db:
        from database.route_persistence import persist_generation
        from gen_road.db_manager import DatabaseManager
        result = persist_generation(
            db=DatabaseManager(cfg), graph=graph, lat=args.lat, lon=args.lon,
            start_node=start, params=params, routes_by_algorithm=routes_by_algorithm,
            counters_by_algorithm=counters_by_algorithm, request_source=args.source,
            algorithm_versions=({a: ALGORITHM_VERSIONS["v28"][a] for a in algorithms}
                                if args.policy == "v28" else None),
        )
        print("persistence:", result, "request_source=" + args.source)
    if len(algorithms) > 1:
        limit = "in total, selected jointly" if args.policy == "v28" else "per algorithm"
        print(f"total_routes={total_routes} (limit: {args.max_routes} {limit})")



if __name__ == "__main__":
    main()
