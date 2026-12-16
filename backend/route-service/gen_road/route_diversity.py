"""Độ trùng giữa các route (v28). Dùng chung cho script đo, bước chọn route và benchmark.

Đoạn đường vật lý = cặp node (nhỏ, lớn). Đồ thị chạy bộ vô hướng và load_graph chỉ giữ
cạnh ngắn nhất giữa hai node, nên cặp này xác định duy nhất một đoạn.

Độ trùng(a, b) = tổng chiều dài đoạn chung / chiều dài route ngắn hơn, trong [0, 1].
Bản core: chỉ tính phần route từ mét thứ trim_m đến cách đích trim_m, cắt theo chiều dài
tích lũy (một đoạn vắt qua mốc được giữ phần nằm trong).
"""
from __future__ import annotations

from typing import Iterable, Sequence

PhysicalKey = tuple

STEM_TRIM_M = 300.0


def physical_key(u, v) -> PhysicalKey:
    return (u, v) if u <= v else (v, u)


def segments(steps: Iterable[tuple]) -> list[tuple[PhysicalKey, float]]:
    """steps = [(u, v, length_m), ...] theo thứ tự đi -> [(physical_key, length_m)]."""
    return [(physical_key(u, v), float(length)) for u, v, length in steps]


def route_segments(route, graph) -> list[tuple[PhysicalKey, float]]:
    """Route của gen_road + RoadGraph -> danh sách đoạn vật lý theo thứ tự đi."""
    return segments((u, v, graph.length(u, v)) for u, v in route.edges)


def kept_lengths(segs: Sequence[tuple[PhysicalKey, float]], trim_m: float = 0.0) -> dict:
    """physical_key -> chiều dài được tính. trim_m > 0: bỏ trim_m mét đầu và cuối (cắt một phần cạnh)."""
    total = sum(length for _, length in segs)
    lo, hi = trim_m, total - trim_m
    result: dict = {}
    pos = 0.0
    for key, length in segs:
        a, b = pos, pos + length
        pos = b
        kept = length if trim_m <= 0 else max(0.0, min(b, hi) - max(a, lo))
        if kept > 0:
            result[key] = result.get(key, 0.0) + kept
    return result


def overlap(a: dict, b: dict) -> float:
    """Độ trùng giữa hai dict physical_key -> chiều dài (từ kept_lengths)."""
    la, lb = sum(a.values()), sum(b.values())
    if la <= 0 or lb <= 0:
        return 0.0
    if len(b) < len(a):
        a, b = b, a
    shared = sum(min(v, b[k]) for k, v in a.items() if k in b)
    return min(1.0, shared / min(la, lb))


def same_loop_key(segs: Sequence[tuple[PhysicalKey, float]]) -> frozenset:
    """Khóa chống trùng không phụ thuộc chiều đi: cùng tập đoạn vật lý = cùng một route."""
    return frozenset(key for key, _ in segs)
