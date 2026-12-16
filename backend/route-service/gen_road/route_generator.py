"""Facade: A1 và A2. policy="v27" (mặc định) giữ nguyên hành vi v27; "v28" bật pool + chọn tập đa dạng."""
from .config import DBConfig, RouteParams
from .graph_core import RoadGraph
from .load_graph import load_subgraph_cached
from .v28 import generate_route_set as _generate_route_set, run_with_policy

def generate_routes(start, lat: float, lon: float, algorithm: str,
                    params: RouteParams, db_config: DBConfig | None = None,
                    *, stop_after_first_route: bool = False, policy: str = "v27"):
    cfg = db_config or DBConfig.from_env()
    key = (cfg.user, cfg.password, cfg.host, cfg.port, cfg.database)
    graph = RoadGraph(load_subgraph_cached(key, lat, lon, params.effective_r_search))
    if algorithm not in ("A1", "A2"):
        raise ValueError(f"Unsupported algorithm: {algorithm}")
    return run_with_policy(algorithm, graph, start, params, policy,
                           stop_after_first_route=stop_after_first_route)


def generate_route_set(start, lat: float, lon: float, params: RouteParams,
                       db_config: DBConfig | None = None, *, policy: str = "v27",
                       algorithms=("A1", "A2"), parallel: bool = False):
    """Sinh route bằng cả A1 và A2 cho một request (điểm vào cho backend).

    Trả (routes_by_algorithm, counters_by_algorithm, seconds_by_algorithm).
    policy="v28": chọn CHUNG từ pool của hai thuật toán, tổng tối đa params.config.max_routes route;
    thứ tự hiển thị = metadata["generation_policy"]["selected_order"] (5 route đầu là nhóm đa dạng nhất).
    """
    cfg = db_config or DBConfig.from_env()
    key = (cfg.user, cfg.password, cfg.host, cfg.port, cfg.database)
    raw = load_subgraph_cached(key, lat, lon, params.effective_r_search)
    return _generate_route_set(raw, start, params, policy, algorithms=algorithms, parallel=parallel)
