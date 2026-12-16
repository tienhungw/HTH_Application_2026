"""Sinh tuyến: LOOP chạy A1 và A2 của nhóm song song trong hai tiến trình; ONE_WAY chạy OW1.

Chính sách v28 (gen_road/v28.py, mặc định): mỗi thuật toán tìm tới 20 ứng viên ("v28-pool", A2 tránh đoạn đã dùng),
rồi tiến trình chính chọn CHUNG từ pool của A1 + A2 tối đa route_max_routes tuyến ít trùng nhau (select_joint) — đúng
như gen_road.route_generator.generate_route_set(..., policy="v28", parallel=True) của nhóm. v27: mỗi thuật toán trả
tối đa route_max_routes tuyến, loại trùng khi lưu.

A1, A2 thuần Python nên chạy bằng thread sẽ bị GIL khóa: dùng ProcessPoolExecutor, mỗi tiến trình giữ một
GraphStore (Linux: fork kế thừa đồ thị đã nạp; Windows: initializer tự nạp từ database).
"""
import asyncio
import concurrent.futures as cf
import logging
import multiprocessing as mp
import random
import time
from dataclasses import dataclass, field, replace

from gen_road.config import POLICIES, AlgorithmConfig, GenerationPolicy, RouteParams
from gen_road.models import Counters, Route
from gen_road.start_selector import select_start
from gen_road.v28 import ALGORITHM_VERSIONS, run_with_policy, select_joint

from app.core.errors import AppException, ErrorCode
from app.graph import graph_store

log = logging.getLogger(__name__)


class OutOfCoverageError(Exception):
    """select_start không tìm được node trong 500 m (ValueError của nhóm). Picklable qua process pool."""


@dataclass
class AlgorithmResult:
    algorithm: str
    start_node: int
    routes: list[Route]
    counters: Counters
    elapsed_s: float
    start_snap_m: float = 0.0
    tolerance: float | None = None  # OW1: dung sai thực dùng (0.10 hoặc 0.20 sau khi nới)


@dataclass
class GenerationResult:
    route_type: str
    params: RouteParams
    start_node: int
    routes_by_algorithm: dict[str, list[Route]]
    counters_by_algorithm: dict[str, Counters]
    timings: dict[str, float] = field(default_factory=dict)
    algorithm_versions: dict[str, str] = field(default_factory=dict)
    selection: dict = field(default_factory=dict)

    @property
    def total_routes(self) -> int:
        return sum(len(r) for r in self.routes_by_algorithm.values())


def build_params(d_target: float, tolerance: float, time_limit_s: float, max_routes: int, seed: int) -> RouteParams:
    config = replace(AlgorithmConfig(), max_routes=max_routes, time_limit_s=time_limit_s)
    return RouteParams(d_target, tolerance, config=config, seed=seed)


# ---------- Chạy trong tiến trình worker ----------

def init_worker(database_url: str) -> None:
    """fork: đồ thị đã có sẵn từ tiến trình cha. spawn: nạp lại từ database."""
    from app.core.logging import setup_logging
    setup_logging()
    if graph_store.is_loaded():
        return
    import psycopg
    with psycopg.connect(database_url) as conn:
        graph_store.set_store(graph_store.GraphStore.load(conn))


def run_loop_algorithm(algorithm: str, lat: float, lon: float, params: RouteParams,
                       policy: str = "v28") -> AlgorithmResult:
    """v28: trả nguyên pool ứng viên (chọn tập ở tiến trình chính); v27: đúng như bản khảo sát."""
    began = time.monotonic()
    graph = graph_store.get_store().subgraph(lat, lon, params.effective_r_search)
    try:
        selection = select_start(graph, lat, lon)
    except ValueError as exc:
        raise OutOfCoverageError(str(exc)) from None
    inner = "v27" if policy == "v27" else "v28-pool"
    routes, counters = run_with_policy(algorithm, graph, selection.node, params, inner,
                                       generation_policy=GenerationPolicy())
    return AlgorithmResult(algorithm, int(selection.node), routes, counters,
                           time.monotonic() - began, selection.distance_m)


def run_one_way(lat: float, lon: float, d_target: float, tolerance: float, max_routes: int) -> AlgorithmResult:
    from app.services import one_way
    began = time.monotonic()
    store = graph_store.get_store()
    graph = store.subgraph(lat, lon, d_target * one_way.RADIUS_FACTOR)
    try:
        start, snap_m = one_way.select_one_way_start(graph, lat, lon)
    except ValueError as exc:
        raise OutOfCoverageError(str(exc)) from None
    routes, counters, used_tolerance = one_way.generate(graph, start, d_target, tolerance=tolerance,
                                                        max_routes=max_routes)
    return AlgorithmResult(one_way.ALGORITHM, int(start), routes, counters, time.monotonic() - began, snap_m,
                           used_tolerance)


# ---------- Tiến trình chính ----------

class GenerationService:
    def __init__(self, settings, database_url: str):
        if settings.route_generation_policy not in POLICIES:
            raise ValueError(f"ROUTE_GENERATION_POLICY must be one of {POLICIES}")
        self.settings = settings
        self.database_url = database_url
        self.policy = settings.route_generation_policy
        self.generation_policy = GenerationPolicy()
        self.executor: cf.ProcessPoolExecutor | None = None

    def start(self) -> None:
        methods = mp.get_all_start_methods()
        context = mp.get_context("fork" if "fork" in methods else "spawn")
        self.executor = cf.ProcessPoolExecutor(max_workers=self.settings.generation_workers, mp_context=context,
                                               initializer=init_worker, initargs=(self.database_url,))
        # Khởi động sẵn các worker (spawn mất vài giây nạp đồ thị) để yêu cầu đầu tiên không bị chậm
        warmups = [self.executor.submit(_ping) for _ in range(self.settings.generation_workers)]
        cf.wait(warmups)

    def shutdown(self) -> None:
        if self.executor:
            self.executor.shutdown(wait=False, cancel_futures=True)

    async def _submit(self, fn, *args):
        loop = asyncio.get_running_loop()
        return await asyncio.wrap_future(self.executor.submit(fn, *args), loop=loop)

    async def _gather_algorithms(self, lat, lon, params: RouteParams, algorithms) -> dict[str, AlgorithmResult]:
        wait_s = params.config.time_limit_s + 1.0
        tasks = {a: asyncio.create_task(self._submit(run_loop_algorithm, a, lat, lon, params, self.policy))
                 for a in algorithms}
        done = {}
        coverage_errors = 0
        for algorithm, task in tasks.items():
            try:
                done[algorithm] = await asyncio.wait_for(asyncio.shield(task), timeout=wait_s)
            except OutOfCoverageError:
                coverage_errors += 1
            except asyncio.TimeoutError:
                log.warning("%s did not finish within %.1fs; ignored", algorithm, wait_s)
            except Exception as exc:  # noqa: BLE001 - bên lỗi thì bỏ qua, bên còn lại vẫn dùng được
                log.warning("%s failed: %s: %s", algorithm, type(exc).__name__, exc)
        if coverage_errors == len(algorithms):
            raise AppException(ErrorCode.OUT_OF_COVERAGE)
        return done

    async def generate_loop(self, lat: float, lon: float, d_target: float) -> GenerationResult:
        s = self.settings
        began = time.monotonic()
        params = build_params(d_target, s.route_tolerance, s.route_algo_time_limit_s, s.route_max_routes,
                              random.randrange(1 << 30))
        results = await self._gather_algorithms(lat, lon, params, ("A1", "A2"))
        timings = {"algorithms_s": time.monotonic() - began}
        if not any(r.routes for r in results.values()):
            log.info("No loop route at (%.6f, %.6f) %.0f m; retrying A1 with tolerance %.2f",
                     lat, lon, d_target, s.route_retry_tolerance)
            params = replace(params, tolerance=s.route_retry_tolerance)
            results = await self._gather_algorithms(lat, lon, params, ("A1",))
            timings["retry_s"] = time.monotonic() - began - timings["algorithms_s"]
        results = {a: r for a, r in results.items() if r.routes}
        if not results:
            raise AppException(ErrorCode.NO_ROUTE_FOUND)
        start_node = next(iter(results.values())).start_node
        for algorithm, r in results.items():
            if r.start_node != start_node:  # select_start xác định nên không xảy ra; phòng hờ
                log.warning("%s used start %s instead of %s; dropped", algorithm, r.start_node, start_node)
        results = {a: r for a, r in results.items() if r.start_node == start_node}
        for algorithm, r in results.items():
            log.info("%s: %d %s in %.2fs (%s)", algorithm, len(r.routes),
                     "candidates" if self.policy == "v28" else "routes", r.elapsed_s, r.counters.stop_reason)
        routes_by = {a: r.routes for a, r in results.items()}
        selection = {}
        if self.policy == "v28":
            t0 = time.monotonic()
            routes_by, selection = await asyncio.to_thread(
                select_joint, routes_by, graph_store.get_store().road_graph, params, self.generation_policy)
            routes_by = {a: rs for a, rs in routes_by.items() if rs}
            timings["selection_s"] = time.monotonic() - t0
            log.info("v28 selection: %d of %d candidates (threshold %s, relaxed %s)", selection["selected"],
                     selection["pool_size"], selection["threshold_used"], selection["diversity_relaxed"])
        versions = ALGORITHM_VERSIONS[self.policy]
        return GenerationResult("LOOP", params, start_node, routes_by,
                                {a: results[a].counters for a in routes_by}, timings,
                                {a: versions[a] for a in routes_by}, selection)

    async def generate_one_way(self, lat: float, lon: float, d_target: float) -> GenerationResult:
        from app.services import one_way
        s = self.settings
        began = time.monotonic()
        try:
            result = await asyncio.wait_for(
                self._submit(run_one_way, lat, lon, d_target, s.route_tolerance, s.route_max_routes),
                timeout=s.route_algo_time_limit_s + 1.0)
        except OutOfCoverageError:
            raise AppException(ErrorCode.OUT_OF_COVERAGE) from None
        except asyncio.TimeoutError:
            log.warning("OW1 did not finish within %.1fs", s.route_algo_time_limit_s + 1.0)
            raise AppException(ErrorCode.NO_ROUTE_FOUND) from None
        if not result.routes:
            raise AppException(ErrorCode.NO_ROUTE_FOUND)
        params = build_params(d_target, result.tolerance, s.route_algo_time_limit_s, s.route_max_routes, 0)
        log.info("OW1: %d routes in %.2fs", len(result.routes), result.elapsed_s)
        return GenerationResult("ONE_WAY", params, result.start_node, {one_way.ALGORITHM: result.routes},
                                {one_way.ALGORITHM: result.counters},
                                {"algorithms_s": time.monotonic() - began})


def _ping() -> bool:
    return graph_store.is_loaded()
