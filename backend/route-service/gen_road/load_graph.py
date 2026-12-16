"""Load a conservative pedestrian graph shared by A1, A2 and A3.

A vehicle's oneway restriction does not restrict pedestrian direction. This
schema has no foot:forward/foot:backward/oneway:foot columns, so eligible
segments are modeled bidirectionally, pending more detailed OSM metadata.
"""
from functools import lru_cache
import math
import networkx as nx
from .db_manager import DatabaseManager
from .pedestrian_access import is_running_accessible


def load_subgraph(db: DatabaseManager, lat: float, lon: float, radius_m: float) -> nx.DiGraph:
    graph = nx.DiGraph()
    with db.connection() as conn:
        with conn.cursor() as cur:
            cur.execute(
                """SELECT node_id, latitude, longitude
                   FROM road_network.nodes
                   WHERE ST_DWithin(geom::geography,
                         ST_SetSRID(ST_MakePoint(%s,%s),4326)::geography,%s)""",
                (lon, lat, radius_m),
            )
            nodes = cur.fetchall()
            node_ids = [row[0] for row in nodes]
            for node_id, nlat, nlon in nodes:
                graph.add_node(node_id, lat=float(nlat), lon=float(nlon))
            if not node_ids:
                return graph
            cur.execute(
                """SELECT e.edge_id, e.from_node, e.to_node, e.distance_m,
                          r.highway, r.foot, r.access, r.sidewalk,
                          r.oneway, e.road_id, ST_AsGeoJSON(r.geom) AS geometry
                   FROM road_network.edges e
                   JOIN road_network.roads r ON r.road_id = e.road_id
                   WHERE e.from_node = ANY(%s) AND e.to_node = ANY(%s)""",
                (node_ids, node_ids),
            )
            for edge_id, u, v, length_m, highway, foot, access, sidewalk, vehicle_oneway, road_id, geometry in cur.fetchall():
                if not is_running_accessible(highway, foot, access, sidewalk):
                    continue
                if u == v:
                    continue
                if length_m is None:
                    raise ValueError(f'Missing distance_m for road_id={road_id}')
                length = float(length_m)
                if not math.isfinite(length) or length <= 0:
                    raise ValueError(f'Invalid distance_m for road_id={road_id}: {length}')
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
    return graph


@lru_cache(maxsize=32)
def load_subgraph_cached(db_key: tuple, lat: float, lon: float, radius_m: float) -> nx.DiGraph:
    from .config import DBConfig
    return load_subgraph(DatabaseManager(DBConfig(*db_key)), lat, lon, radius_m)
