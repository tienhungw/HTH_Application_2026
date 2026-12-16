"""Tuyến đã sinh (road_network.generated_routes) và lựa chọn tuyến (route_app.route_selections)."""
import json
import uuid
from dataclasses import dataclass
from datetime import datetime


@dataclass
class RouteRow:
    route_id: uuid.UUID
    request_id: uuid.UUID
    algorithm: str
    distance_m: float
    geometry: dict
    route_type: str
    # Chỉ có khi tuyến thuộc một lần gợi ý của route-service
    in_suggestion: bool
    rank: int | None
    score: float | None          # Fuzzy S (0–1); dữ liệu cũ: điểm luật
    breakdown: dict | None
    weight_kg: float | None
    assumed_speed_kmh: float | None
    ranking_score: float | None = None


@dataclass
class SelectionRow:
    run_id: uuid.UUID
    route_id: uuid.UUID
    request_id: uuid.UUID
    selected_at: datetime


def find_route(cur, route_id) -> RouteRow | None:
    # Tuyến từ dữ liệu cũ của nhóm không có dòng suggestions: suy kiểu tuyến từ thuật toán
    cur.execute(
        """SELECT gr.route_id, gr.request_id, ar.algorithm, gr.distance_m, ST_AsGeoJSON(gr.geom, 7),
                  COALESCE(s.route_type, CASE WHEN ar.algorithm = 'OW1' THEN 'ONE_WAY' ELSE 'LOOP' END),
                  s.request_id IS NOT NULL, sr.rank, COALESCE(sr.fuzzy_s, sr.final_score), sr.score_breakdown,
                  s.weight_kg, s.assumed_speed_kmh, CASE WHEN sr.fuzzy_s IS NOT NULL THEN sr.final_score END
           FROM road_network.generated_routes gr
           JOIN road_network.algorithm_runs ar ON ar.run_id = gr.run_id
           LEFT JOIN route_app.suggestions s ON s.request_id = gr.request_id
           LEFT JOIN route_app.suggested_routes sr ON sr.request_id = gr.request_id AND sr.route_id = gr.route_id
           WHERE gr.route_id = %s""", (str(route_id),))
    r = cur.fetchone()
    if r is None:
        return None
    return RouteRow(r[0], r[1], r[2], float(r[3]), json.loads(r[4]), r[5], r[6], r[7],
                    None if r[8] is None else float(r[8]), r[9],
                    None if r[10] is None else float(r[10]), None if r[11] is None else float(r[11]),
                    None if r[12] is None else float(r[12]))


def insert_selection(cur, *, run_id, route_id, request_id, user_id) -> SelectionRow:
    """Ghi nhận lựa chọn; run_id đã có thì giữ nguyên dòng cũ. Trả về dòng hiện có trong bảng."""
    cur.execute(
        """INSERT INTO route_app.route_selections (run_id, route_id, request_id, user_id)
           VALUES (%s, %s, %s, %s) ON CONFLICT (run_id) DO NOTHING""",
        (str(run_id), str(route_id), str(request_id), str(user_id)))
    cur.execute("SELECT run_id, route_id, request_id, selected_at FROM route_app.route_selections WHERE run_id = %s",
                (str(run_id),))
    r = cur.fetchone()
    return SelectionRow(r[0], r[1], r[2], r[3])
