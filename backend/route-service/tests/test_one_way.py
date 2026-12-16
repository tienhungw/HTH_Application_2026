"""OW1 trên đồ thị dựng tay: lưới 21 × 21 node cách nhau ~100 m."""
import math

import networkx as nx
import pytest

from gen_road.graph_core import RoadGraph
from gen_road.geo_utils import bearing_deg, haversine_m

from app.services import one_way
from tests.conftest import add_road

LAT0, LON0 = 20.95, 105.75
STEP_DEG = 0.0009  # ~100 m
N = 21


def node_id(i, j):
    return i * 100 + j


def grid(highway_of=lambda i, j, horizontal: "residential") -> RoadGraph:
    g = nx.DiGraph()
    for i in range(N):
        for j in range(N):
            g.add_node(node_id(i, j), lat=LAT0 + i * STEP_DEG, lon=LON0 + j * STEP_DEG)
    for i in range(N):
        for j in range(N):
            for di, dj, horizontal in ((0, 1, True), (1, 0, False)):
                if i + di < N and j + dj < N:
                    a, b = node_id(i, j), node_id(i + di, j + dj)
                    pa, pb = (g.nodes[a]["lat"], g.nodes[a]["lon"]), (g.nodes[b]["lat"], g.nodes[b]["lon"])
                    add_road(g, a, b, haversine_m(pa, pb), highway_of(i, j, horizontal), edge_id=a * 10000 + b)
    return RoadGraph(g)


CENTER = node_id(10, 10)


def test_routes_within_tolerance_simple_and_varied_directions():
    graph = grid()
    routes, counters, tol = one_way.generate(graph, CENTER, 800, tolerance=0.10, max_routes=10)
    assert tol == 0.10
    assert 5 <= len(routes) <= 10
    origin = graph.point(CENTER)
    sectors = set()
    for route in routes:
        assert route.algorithm == "OW1"
        assert route.nodes[0] == CENTER and route.nodes[-1] != CENTER
        assert len(set(route.nodes)) == len(route.nodes)
        assert all(graph.graph.has_edge(u, v) for u, v in route.edges)
        assert 720 <= route.distance_m <= 880
        assert route.distance_m == pytest.approx(sum(graph.length(u, v) for u, v in route.edges))
        sectors.add(int(bearing_deg(origin, graph.point(route.nodes[-1])) // 30))
    assert len(sectors) >= 5
    assert counters.stop_reason in ("max_routes", "exhausted")


def test_no_duplicate_routes():
    routes, _, _ = one_way.generate(grid(), CENTER, 800, max_routes=10)
    sets = [one_way.edge_set(r) for r in routes]
    for i in range(len(sets)):
        for j in range(i + 1, len(sets)):
            assert one_way.jaccard(sets[i], sets[j]) < 0.85


def test_prefers_small_roads_over_major_roads():
    # Hàng ngang i = 10 (đi thẳng về phía đông) là đường primary; các hàng khác là residential
    graph = grid(lambda i, j, horizontal: "primary" if horizontal and i == 10 else "residential")
    routes, _, _ = one_way.generate(graph, CENTER, 1000, max_routes=10)
    east = [r for r in routes if r.nodes[-1] == node_id(10, 20)]
    for route in east:
        major = sum(graph.graph[u][v]["highway"] == "primary" for u, v in route.edges)
        assert major < len(route.edges)
    # Đường đi tới node bất kỳ: không đi dọc đường primary khi có đường nhỏ dài tương đương
    paths, length = one_way._shortest_tree(graph, CENTER, 1000)
    target = node_id(11, 20)
    path = paths[target]
    on_primary = sum(graph.graph[u][v]["highway"] == "primary" for u, v in zip(path, path[1:]))
    assert on_primary == 0
    assert length[target] == pytest.approx(sum(graph.length(u, v) for u, v in zip(path, path[1:])))


def test_relaxes_tolerance_when_not_enough_candidates():
    # Đường thẳng một chiều dài 10 đoạn x 100 m: chỉ một hướng
    g = nx.DiGraph()
    for k in range(12):
        g.add_node(k, lat=LAT0, lon=LON0 + k * STEP_DEG)
    for k in range(11):
        add_road(g, k, k + 1, 95.0, edge_id=k + 1)
    graph = RoadGraph(g)
    routes, _, tol = one_way.generate(graph, 0, 1000, tolerance=0.10, max_routes=10)
    assert tol == 0.20
    assert routes and all(800 <= r.distance_m <= 1200 for r in routes)


def test_penalty_table():
    assert one_way.penalty("primary") == 1.6
    assert one_way.penalty("secondary_link") == 1.6
    assert one_way.penalty("tertiary_link") == 1.6
    assert one_way.penalty("tertiary") == 1.2
    assert one_way.penalty("footway") == 0.85
    assert one_way.penalty("path") == 0.85
    assert one_way.penalty("residential") == 1.0
    assert one_way.penalty(None) == 1.0


def test_start_selection():
    graph = grid()
    lat, lon = graph.point(CENTER)
    start, snap = one_way.select_one_way_start(graph, lat + 0.0001, lon)
    assert start == CENTER and snap < 20
    with pytest.raises(ValueError):
        one_way.select_one_way_start(graph, LAT0 - 0.05, LON0)  # cách lưới ~5.5 km


def test_validate_path_rejects_repeated_node():
    graph = grid()
    a, b = node_id(10, 10), node_id(10, 11)
    length = graph.length(a, b) * 2
    from gen_road.models import Route
    route = Route([a, b, a], [(a, b), (b, a)], length, "OW1")
    assert one_way.validate_path(route, graph, 0, math.inf) == (False, "repeated_node")
