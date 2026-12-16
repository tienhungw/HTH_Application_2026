"""Chọn node xuất phát (start) từ toạ độ GPS của người chạy.

Thay cho cách cũ (node gần nhất tuyệt đối theo độ lệch lat/lon), hàm này:
  1. đo khoảng cách bằng haversine (mét);
  2. xét K node gần nhất trong bán kính ``search_radius_m``;
  3. ưu tiên node "đủ điều kiện sinh vòng": có >= 2 cạnh ra, >= 2 cạnh vào,
     nằm trong thành phần song liên thông (BCC) và thành phần liên thông mạnh
     (SCC) đủ lớn, nên A1 (đặc biệt v2) có khả năng ra route;
  4. nếu không có node nào đủ điều kiện thì dùng node gần nhất (có cảnh báo);
  5. nếu toạ độ quá xa mạng đường thì báo lỗi rõ ràng.
"""
import logging
from dataclasses import dataclass
from typing import Hashable, Optional

import networkx as nx

from .geo_utils import haversine_m
from .graph_core import RoadGraph

log = logging.getLogger(__name__)

DEFAULT_K = 10
DEFAULT_SEARCH_RADIUS_M = 200.0
DEFAULT_MAX_SNAP_M = 500.0
DEFAULT_MIN_BLOCK_SIZE = 8


@dataclass(frozen=True)
class StartSelection:
    node: Hashable
    distance_m: float          # khoảng cách từ toạ độ nhập tới node (mét)
    qualified: bool            # node có đạt điều kiện sinh vòng không
    reason: str                # lý do chọn, dùng để log/báo cáo
    nearest_node: Hashable     # node gần nhất tuyệt đối (để so sánh với cách cũ)
    nearest_distance_m: float


def _neighbours(graph: RoadGraph, node):
    succ = set(graph.graph.successors(node)) - {node}
    pred = set(graph.graph.predecessors(node)) - {node}
    return succ, pred


def _largest_block_sizes(graph: RoadGraph, nodes) -> dict:
    """Kích thước BCC lớn nhất chứa mỗi node (đồ thị vô hướng, như v2 dùng)."""
    wanted = set(nodes)
    sizes = {n: 0 for n in wanted}
    undirected = graph.graph.to_undirected()
    for comp in nx.biconnected_components(undirected):
        hit = wanted & comp
        if hit:
            size = len(comp)
            for n in hit:
                if size > sizes[n]:
                    sizes[n] = size
    return sizes


def _scc_sizes(graph: RoadGraph, nodes) -> dict:
    """Kích thước SCC chứa mỗi node (có chu trình có hướng đi qua node hay không)."""
    wanted = set(nodes)
    sizes = {}
    for comp in nx.strongly_connected_components(graph.graph):
        hit = wanted & comp
        for n in hit:
            sizes[n] = len(comp)
    return sizes


def select_start(graph: RoadGraph, lat: float, lon: float, *,
                 k: int = DEFAULT_K,
                 search_radius_m: float = DEFAULT_SEARCH_RADIUS_M,
                 max_snap_m: float = DEFAULT_MAX_SNAP_M,
                 min_block_size: int = DEFAULT_MIN_BLOCK_SIZE) -> StartSelection:
    if not graph.graph.nodes:
        raise ValueError("Đồ thị rỗng, không chọn được node start")
    origin = (lat, lon)
    ranked = sorted(((haversine_m(origin, graph.point(n)), str(n), n)
                     for n in graph.nodes))
    nearest_d, _, nearest = ranked[0]
    if nearest_d > max_snap_m:
        raise ValueError(
            f"Toạ độ ({lat}, {lon}) cách node gần nhất {nearest_d:.0f} m, "
            f"vượt ngưỡng {max_snap_m:.0f} m: không nằm trên mạng đường")

    nearby = [(d, n) for d, _, n in ranked if d <= search_radius_m][:k]
    if not nearby:  # bán kính nhỏ hơn khoảng cách tới node gần nhất
        nearby = [(nearest_d, nearest)]
    nodes = [n for _, n in nearby]
    block = _largest_block_sizes(graph, nodes)
    scc = _scc_sizes(graph, nodes)

    def failure(n) -> Optional[str]:
        succ, pred = _neighbours(graph, n)
        if len(succ) < 2:
            return f"chỉ có {len(succ)} cạnh ra (cần >= 2)"
        if len(pred) < 2:
            return f"chỉ có {len(pred)} cạnh vào (cần >= 2)"
        if block[n] < min_block_size:
            return f"BCC chứa node chỉ có {block[n]} node (cần >= {min_block_size})"
        if scc.get(n, 0) < min_block_size:
            return f"SCC chứa node chỉ có {scc.get(n, 0)} node (cần >= {min_block_size})"
        return None

    for d, n in nearby:  # nearby đã sắp theo khoảng cách tăng dần
        if failure(n) is None:
            why = ("node gần nhất đủ điều kiện" if n == nearest
                   else f"bỏ qua node gần hơn {nearest!r} ({failure(nearest) or 'ok'})")
            return StartSelection(n, d, True, why, nearest, nearest_d)

    reason = (f"không node nào trong {search_radius_m:.0f} m đủ điều kiện; "
              f"dùng node gần nhất ({failure(nearest)})")
    log.warning("select_start: %s", reason)
    return StartSelection(nearest, nearest_d, False, reason, nearest, nearest_d)
