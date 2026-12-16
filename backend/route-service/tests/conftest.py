import os
import sys
from pathlib import Path

import networkx as nx
import pytest

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

# Test API không nạp đồ thị, không mở process pool
os.environ.setdefault("INTERNAL_API_TOKEN", "test-internal-token")


def pytest_collection_modifyitems(config, items):
    if os.getenv("DATABASE_URL"):
        return
    skip = pytest.mark.skip(reason="DATABASE_URL không được đặt")
    for item in items:
        if "db" in item.keywords:
            item.add_marker(skip)


def add_road(graph: nx.DiGraph, u, v, length, highway="residential", edge_id=None, road_id=1):
    """Thêm cạnh hai chiều như load_subgraph."""
    for a, b in ((u, v), (v, u)):
        graph.add_edge(a, b, edge_id=edge_id or (u * 1000 + v), length_m=float(length), oneway=False,
                       vehicle_oneway=None, road_id=road_id, highway=highway, foot=None, access=None,
                       sidewalk=None, geometry=None)
