"""Đồ thị giả lập dạng mạng đường đô thị để benchmark A1/A2 khi không có DB.

Lưới bị nhiễu (khoảng cách nút giao ~70-130 m), xoá ngẫu nhiên một phần cạnh,
chia nhỏ mỗi đoạn thành các nút trung gian (giống OSM: cạnh ~25-45 m),
thêm vài ngõ cụt. Mọi cạnh hai chiều, length_m = độ dài thực của polyline
nhân hệ số cong nhỏ (>= khoảng cách chim bay), như load_graph.py.
"""
import math
import random

import networkx as nx

M_PER_DEG_LAT = 111_195.0


def build(center=(20.9700, 105.7700), half_size_m=4000.0, spacing_m=95.0,
          drop_ratio=0.22, deadend_ratio=0.08, seed=1):
    rng = random.Random(seed)
    lat0, lon0 = center
    m_per_deg_lon = M_PER_DEG_LAT * math.cos(math.radians(lat0))

    def to_ll(x, y):
        return (lat0 + y / M_PER_DEG_LAT, lon0 + x / m_per_deg_lon)

    n = int(2 * half_size_m / spacing_m)
    pos = {}
    for i in range(n + 1):
        for j in range(n + 1):
            x = -half_size_m + i * spacing_m + rng.uniform(-0.25, 0.25) * spacing_m
            y = -half_size_m + j * spacing_m + rng.uniform(-0.25, 0.25) * spacing_m
            pos[(i, j)] = (x, y)
    G = nx.DiGraph()
    next_id = [1]
    ids = {}

    def nid(key):
        if key not in ids:
            ids[key] = next_id[0]
            next_id[0] += 1
            lat, lon = to_ll(*pos[key]) if key in pos else key[1]
            G.add_node(ids[key], lat=lat, lon=lon)
        return ids[key]

    def add_road(a_xy, b_xy, a_id, b_id):
        seg = math.dist(a_xy, b_xy)
        parts = max(1, int(seg // rng.uniform(25, 45)))
        prev_id, prev_xy = a_id, a_xy
        for k in range(1, parts + 1):
            if k == parts:
                cur_id, cur_xy = b_id, b_xy
            else:
                t = k / parts
                cur_xy = (a_xy[0] + t * (b_xy[0] - a_xy[0]) + rng.uniform(-3, 3),
                          a_xy[1] + t * (b_xy[1] - a_xy[1]) + rng.uniform(-3, 3))
                cur_id = next_id[0]
                next_id[0] += 1
                lat, lon = to_ll(*cur_xy)
                G.add_node(cur_id, lat=lat, lon=lon)
            length = math.dist(prev_xy, cur_xy) * rng.uniform(1.0, 1.04)
            for u, v in ((prev_id, cur_id), (cur_id, prev_id)):
                G.add_edge(u, v, length_m=length, oneway=False, geometry=None)
            prev_id, prev_xy = cur_id, cur_xy

    for i in range(n + 1):
        for j in range(n + 1):
            for di, dj in ((1, 0), (0, 1)):
                k = (i + di, j + dj)
                if k not in pos or rng.random() < drop_ratio:
                    continue
                add_road(pos[(i, j)], pos[k], nid((i, j)), nid(k))
    # Ngõ cụt
    for key in list(pos):
        if key in ids and rng.random() < deadend_ratio:
            x, y = pos[key]
            ang = rng.uniform(0, 2 * math.pi)
            L = rng.uniform(40, 120)
            end_xy = (x + L * math.cos(ang), y + L * math.sin(ang))
            end_id = next_id[0]
            next_id[0] += 1
            G.add_node(end_id, lat=to_ll(*end_xy)[0], lon=to_ll(*end_xy)[1])
            add_road((x, y), end_xy, ids[key], end_id)
    G.remove_nodes_from([v for v in list(G) if G.degree(v) == 0])
    largest = max(nx.weakly_connected_components(G), key=len)
    return G.subgraph(largest).copy()


def crop(G, lat, lon, radius_m):
    """Giống load_subgraph: chỉ giữ nút trong bán kính r_search."""
    from gen_road.geo_utils import haversine_m
    keep = [v for v, d in G.nodes(data=True)
            if haversine_m((lat, lon), (d['lat'], d['lon'])) <= radius_m]
    return G.subgraph(keep).copy()
