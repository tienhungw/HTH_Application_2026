"""RoadGraph wrapper around a raw NetworkX directed graph."""
from typing import Hashable, Iterable
import math
import networkx as nx
from .models import PhysicalEdge, physical_key


class RoadGraph:
    def __init__(self, graph: nx.DiGraph):
        self.graph = graph

    def __contains__(self, node: Hashable) -> bool:
        return node in self.graph

    @property
    def nodes(self):
        return self.graph.nodes

    def point(self, node):
        data = self.graph.nodes[node]
        return (float(data["lat"]), float(data["lon"]))

    def length(self, u, v) -> float:
        data = self.graph[u][v]
        if "length_m" not in data:
            raise ValueError(f"Missing length_m for edge {u!r}->{v!r}")
        length = float(data["length_m"])
        if not math.isfinite(length) or length <= 0:
            raise ValueError(f"Invalid length_m for edge {u!r}->{v!r}: {length}")
        return length

    def degree(self, node) -> int:
        neighbors = set(self.graph.predecessors(node)) | set(self.graph.successors(node))
        neighbors.discard(node)
        return len(neighbors)

    @staticmethod
    def physical_key(u, v) -> PhysicalEdge:
        return physical_key(u, v)

    def is_oneway(self, u, v) -> bool:
        return bool(self.graph[u][v].get("oneway", False))

    def edge_geometry(self, u, v):
        return self.graph[u][v].get("geometry")

    def subgraph(self, nodes: Iterable) -> "RoadGraph":
        return RoadGraph(self.graph.subgraph(nodes).copy())
