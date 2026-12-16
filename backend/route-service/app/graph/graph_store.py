"""Đồ thị đi bộ toàn khu vực trong RAM và chỉ mục không gian ô lưới.

load_subgraph_cached của nhóm cache theo đúng tọa độ nên gần như không trúng, mỗi yêu cầu đọc lại database.
Ở đây đọc một lần lúc khởi động (cùng câu SQL, cùng is_running_accessible, cùng cách dựng cạnh như
gen_road/load_graph.load_subgraph), rồi cắt đồ thị con theo bán kính trong RAM.
"""
import logging
import math
import time
from collections import defaultdict
from dataclasses import dataclass

import networkx as nx
import numpy as np
from pyproj import Geod

from gen_road.graph_core import RoadGraph
from gen_road.pedestrian_access import is_running_accessible

log = logging.getLogger(__name__)

CELL_DEG = 0.005  # ≈ 500 m
_GEOD = Geod(ellps="WGS84")

NODES_SQL = "SELECT node_id, latitude, longitude FROM road_network.nodes"
# Như load_subgraph nhưng không lọc ANY(node_ids): lấy mọi cạnh giữa hai node của bảng nodes
EDGES_SQL = """SELECT e.edge_id, e.from_node, e.to_node, e.distance_m,
                      r.highway, r.foot, r.access, r.sidewalk,
                      r.oneway, e.road_id, ST_AsGeoJSON(r.geom) AS geometry
               FROM road_network.edges e
               JOIN road_network.roads r ON r.road_id = e.road_id"""


@dataclass(frozen=True)
class Bounds:
    min_lat: float
    max_lat: float
    min_lon: float
    max_lon: float

    def contains(self, lat: float, lon: float, margin_deg: float = 0.0) -> bool:
        return (self.min_lat - margin_deg <= lat <= self.max_lat + margin_deg
                and self.min_lon - margin_deg <= lon <= self.max_lon + margin_deg)


def _cell(lat: float, lon: float) -> tuple[int, int]:
    return (math.floor(lon / CELL_DEG), math.floor(lat / CELL_DEG))


def add_edge_rows(graph: nx.DiGraph, rows) -> None:
    """Thân vòng lặp dựng cạnh của load_subgraph (giữ nguyên thứ tự kiểm tra và thuộc tính)."""
    geometries = {}  # road_id -> chuỗi GeoJSON dùng chung: nhiều cạnh cùng một road
    for edge_id, u, v, length_m, highway, foot, access, sidewalk, vehicle_oneway, road_id, geometry in rows:
        if u not in graph or v not in graph:
            continue
        if not is_running_accessible(highway, foot, access, sidewalk):
            continue
        if u == v:
            continue
        if length_m is None:
            raise ValueError(f'Missing distance_m for road_id={road_id}')
        length = float(length_m)
        if not math.isfinite(length) or length <= 0:
            raise ValueError(f'Invalid distance_m for road_id={road_id}: {length}')
        geometry = geometries.setdefault(road_id, geometry)
        for a, b, geom in ((u, v, geometry), (v, u, None)):
            # nx.DiGraph cannot represent parallel arcs. Preserve the
            # shortest one deterministically for shortest-path routing.
            if graph.has_edge(a, b) and graph[a][b]['length_m'] <= length:
                continue
            graph.add_edge(
                a, b, edge_id=edge_id, length_m=length, oneway=False,
                vehicle_oneway=vehicle_oneway, road_id=road_id,
                highway=highway, foot=foot, access=access,
                sidewalk=sidewalk, geometry=geom,
            )


class GraphStore:
    def __init__(self, graph: nx.DiGraph):
        self.graph = graph
        self.road_graph = RoadGraph(graph)
        self._ids = np.fromiter(graph.nodes, dtype=np.int64, count=graph.number_of_nodes())
        self._lat = np.array([graph.nodes[n]["lat"] for n in self._ids], dtype=float)
        self._lon = np.array([graph.nodes[n]["lon"] for n in self._ids], dtype=float)
        cells = defaultdict(list)
        for i, (lat, lon) in enumerate(zip(self._lat, self._lon)):
            cells[_cell(lat, lon)].append(i)
        self._cells = {k: np.array(v, dtype=np.int64) for k, v in cells.items()}
        if len(self._ids):
            self.bounds = Bounds(float(self._lat.min()), float(self._lat.max()),
                                 float(self._lon.min()), float(self._lon.max()))
        else:
            self.bounds = Bounds(0.0, 0.0, 0.0, 0.0)

    @classmethod
    def load(cls, conn) -> "GraphStore":
        began = time.monotonic()
        graph = nx.DiGraph()
        with conn.cursor() as cur:
            cur.execute(NODES_SQL)
            for node_id, nlat, nlon in cur.fetchall():
                graph.add_node(node_id, lat=float(nlat), lon=float(nlon))
            cur.execute(EDGES_SQL)
            add_edge_rows(graph, cur.fetchall())
        store = cls(graph)
        log.info("Graph loaded: %d nodes, %d arcs in %.1fs", graph.number_of_nodes(),
                 graph.number_of_edges(), time.monotonic() - began)
        return store

    def nodes_within(self, lat: float, lon: float, radius_m: float) -> list:
        """Node trong bán kính: lọc theo ô lưới rồi đo khoảng cách trắc địa WGS84.

        Dùng ellipsoid (như ST_DWithin trên geography của PostGIS) thay vì Haversine cầu để tập node
        giống load_subgraph cả ở sát biên (Haversine lệch tới ~0.5% so với PostGIS).
        """
        dlat = radius_m / 110_574.0 * 1.01
        dlon = radius_m / (111_320.0 * max(0.01, math.cos(math.radians(lat)))) * 1.01
        x0, y0 = _cell(lat - dlat, lon - dlon)
        x1, y1 = _cell(lat + dlat, lon + dlon)
        parts = [self._cells[(x, y)] for x in range(x0, x1 + 1) for y in range(y0, y1 + 1)
                 if (x, y) in self._cells]
        if not parts:
            return []
        idx = np.concatenate(parts)
        lats, lons = self._lat[idx], self._lon[idx]
        _, _, dist = _GEOD.inv(np.full(len(idx), lon), np.full(len(idx), lat), lons, lats)
        return self._ids[idx[dist <= radius_m]].tolist()

    def subgraph(self, lat: float, lon: float, radius_m: float) -> RoadGraph:
        return RoadGraph(self.graph.subgraph(self.nodes_within(lat, lon, radius_m)).copy())


# Mỗi tiến trình (chính và worker) giữ một GraphStore
_STORE: GraphStore | None = None


def get_store() -> GraphStore:
    if _STORE is None:
        raise RuntimeError("Graph is not loaded")
    return _STORE


def set_store(store: GraphStore | None) -> None:
    global _STORE
    _STORE = store


def is_loaded() -> bool:
    return _STORE is not None
