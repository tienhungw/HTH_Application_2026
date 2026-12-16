"""Extract ordered, verifiable edge identities from a frozen Route and RoadGraph."""
from dataclasses import dataclass
from typing import Any


@dataclass(frozen=True)
class OrderedRouteEdges:
    node_ids: tuple[int, ...]
    edge_ids: tuple[int, ...]
    road_ids: tuple[int, ...]
    directed_steps: tuple[tuple[int, int], ...]


def extract_ordered_route_edges(route: Any, graph: Any, *, require_closed: bool = True) -> OrderedRouteEdges:
    """Fail closed: never guess an edge_id from a road_id or node pair in SQL.

    require_closed=False: open one-way route (OW1) with at least one step.
    """
    raw = graph.graph if hasattr(getattr(graph, "graph", None), "has_edge") else graph
    nodes = tuple(int(n) for n in route.nodes)
    steps = tuple((int(u), int(v)) for u, v in route.edges)
    if require_closed and (len(nodes) < 3 or nodes[0] != nodes[-1]):
        raise ValueError("Route must be a closed loop with at least two steps")
    if not require_closed and len(nodes) < 2:
        raise ValueError("Route must have at least one step")
    if len(steps) != len(nodes) - 1:
        raise ValueError("Route.edges and Route.nodes have inconsistent lengths")
    edge_ids, road_ids = [], []
    for i, ((u, v), a, b) in enumerate(zip(steps, nodes, nodes[1:]), start=1):
        if (u, v) != (a, b):
            raise ValueError(f"Step {i}: edge ({u},{v}) does not match nodes ({a},{b})")
        if not raw.has_edge(u, v):
            raise ValueError(f"Step {i}: graph has no directed edge {u}->{v}")
        attrs = raw[u][v]
        edge_id, road_id = attrs.get("edge_id"), attrs.get("road_id")
        if edge_id is None or road_id is None:
            raise ValueError(f"Step {i}: missing edge_id or road_id on graph edge {u}->{v}")
        edge_ids.append(int(edge_id))
        road_ids.append(int(road_id))
    return OrderedRouteEdges(nodes, tuple(edge_ids), tuple(road_ids), steps)


def verify_edges_in_database(cursor: Any, ordered: OrderedRouteEdges) -> None:
    """Verify the exact original DB edge for each step; reversed pedestrian steps are valid.

    Requires edge_id to be unique in road_network.edges. Rejects ambiguous IDs.
    """
    cursor.execute(
        """SELECT edge_id, road_id, from_node, to_node
           FROM road_network.edges WHERE edge_id = ANY(%s)""",
        (list(ordered.edge_ids),),
    )
    found = {}
    for eid, rid, u, v in cursor.fetchall():
        found.setdefault(int(eid), []).append((int(rid), int(u), int(v)))
    for i, (eid, rid, (u, v)) in enumerate(
        zip(ordered.edge_ids, ordered.road_ids, ordered.directed_steps), 1
    ):
        records = found.get(eid, [])
        if len(records) != 1:
            raise ValueError(f"Step {i}: edge_id={eid} missing or non-unique in DB")
        db_road, db_u, db_v = records[0]
        if db_road != rid or (u, v) not in ((db_u, db_v), (db_v, db_u)):
            raise ValueError(f"Step {i}: DB edge_id={eid} mismatches road_id or endpoints")
