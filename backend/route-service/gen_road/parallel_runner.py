"""Chạy A1 và A2 song song trên 2 tiến trình (v27).

Không dùng thread: A1/A2 là code Python thuần tốn CPU, GIL khiến 2 thread
chỉ thay nhau dùng 1 nhân -> mỗi thuật toán chỉ còn ~1/2 thời gian CPU.
Ở đây mỗi thuật toán chạy trong một PROCESS riêng, có đủ time_limit_s riêng,
nên thời gian thực của một request BOTH ~= max(t_A1, t_A2) + chi phí gửi đồ thị.

Kết quả từng thuật toán giống chế độ tuần tự (cùng đồ thị, cùng tham số,
cùng seed) — trừ khi thuật toán chạm timeout, vì khi đó số route phụ thuộc
tốc độ CPU (giống hệt chế độ tuần tự trên một máy khác tốc độ).

Đồ thị được pickle nguyên vẹn (giữ thứ tự node/cạnh và cả geometry, vì A2
dùng geometry trong overlap_penalty) thay vì để tiến trình con tự tải lại từ
DB (truy vấn không ORDER BY có thể trả thứ tự khác -> kết quả khác).

Trên Windows (spawn), mã gọi phải nằm dưới `if __name__ == "__main__":`
(gen_road/main.py đã có). Với backend nên giữ một pool sống suốt vòng đời
server qua get_pool() để không tốn 1–2 s khởi tạo tiến trình mỗi request.
"""
from __future__ import annotations

import atexit
import time
from concurrent.futures import ProcessPoolExecutor
from typing import Iterable

_POOL: ProcessPoolExecutor | None = None


def get_pool(max_workers: int = 2) -> ProcessPoolExecutor:
    """Pool dùng lại giữa các request (tạo lần đầu khi cần)."""
    global _POOL
    if _POOL is None:
        _POOL = ProcessPoolExecutor(max_workers=max_workers)
        atexit.register(shutdown_pool)
    return _POOL


def shutdown_pool() -> None:
    global _POOL
    if _POOL is not None:
        _POOL.shutdown(wait=True, cancel_futures=True)
        _POOL = None


def _worker(raw_graph, start, algorithm: str, params, stop_after_first_route: bool, policy: str = "v27",
            generation_policy=None):
    """Chạy trong tiến trình con. Trả (routes, counters, giây thực)."""
    from .graph_core import RoadGraph
    from .v28 import run_with_policy
    began = time.monotonic()
    graph = RoadGraph(raw_graph)
    routes, counters = run_with_policy(algorithm, graph, start, params, policy,
                                       generation_policy=generation_policy,
                                       stop_after_first_route=stop_after_first_route)
    return routes, counters, time.monotonic() - began


def run_parallel(raw_graph, start, params, algorithms: Iterable[str] = ("A1", "A2"), *,
                 stop_after_first_route: bool = False, pool: ProcessPoolExecutor | None = None,
                 policy: str = "v27", generation_policy=None):
    """Chạy các thuật toán song song.

    Trả dict {algorithm: (routes, counters, worker_seconds)} theo đúng thứ tự
    `algorithms`. Lỗi trong tiến trình con được ném lại ở đây.
    """
    algorithms = tuple(algorithms)
    if stop_after_first_route and any(a != "A2" for a in algorithms):
        raise ValueError("--stop-after-first-route is supported only for A2")
    executor = pool or get_pool(max(2, len(algorithms)))
    futures = {alg: executor.submit(_worker, raw_graph, start, alg, params,
                                    stop_after_first_route and alg == "A2", policy, generation_policy)
               for alg in algorithms}
    return {alg: futures[alg].result() for alg in algorithms}
