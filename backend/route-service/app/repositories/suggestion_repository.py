"""route_app.suggestions và route_app.suggested_routes."""
import json
import uuid
from dataclasses import dataclass


@dataclass
class RankedRoute:
    """Một tuyến của lần xếp hạng: đủ để tái lập điểm và huấn luyện lại (app/ml/retrain.py)."""
    route_id: str
    rank: int
    shown: bool
    fuzzy_s: float              # điểm Fuzzy S (0–1), hiển thị ở app
    final_score: float          # điểm xếp hạng của mô hình đang chạy (core_B: 10 · S + hiệu chỉnh)
    breakdown: dict             # điểm từng tiêu chí Fuzzy
    ranker_input: dict          # 11 cột đầu vào RouteRanker lúc xếp hạng


@dataclass
class SuggestionRow:
    request_id: uuid.UUID
    user_id: uuid.UUID
    route_type: str
    goal_type: str
    goal_value: float
    target_distance_m: float
    weight_kg: float | None
    assumed_speed_kmh: float | None
    weather: dict
    scoring_mode: str
    model_version: str | None = None
    preferences: dict | None = None


@dataclass
class ShownRouteRow:
    route_id: uuid.UUID
    rank: int
    algorithm: str
    distance_m: float
    geometry: dict
    score: float               # Fuzzy S (0–1); dữ liệu trước bản này: điểm luật
    breakdown: dict
    ranking_score: float | None = None   # điểm core_B (null với dữ liệu trước bản này)


def _float(value):
    return None if value is None else float(value)


def insert_suggestion(cur, *, request_id, user_id, route_type, goal_type, goal_value, target_distance_m,
                      weight_kg, assumed_speed_kmh, origin_lat, origin_lng, weather: dict, scoring_mode: str,
                      elapsed_ms: int, model_version: str | None = None, preferences: dict | None = None) -> None:
    cur.execute(
        """INSERT INTO route_app.suggestions
           (request_id, user_id, route_type, goal_type, goal_value, target_distance_m, weight_kg,
            assumed_speed_kmh, origin_lat, origin_lng, weather, scoring_mode, model_version, elapsed_ms, preferences)
           VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s::jsonb, %s, %s, %s, %s::jsonb)""",
        (str(request_id), str(user_id), route_type, goal_type, round(goal_value, 2), round(target_distance_m, 1),
         None if weight_kg is None else round(weight_kg, 1),
         None if assumed_speed_kmh is None else round(assumed_speed_kmh, 1),
         origin_lat, origin_lng, json.dumps(weather, ensure_ascii=False), scoring_mode, model_version, elapsed_ms,
         None if preferences is None else json.dumps(preferences)))


def insert_ranked(cur, request_id, ranked: list[RankedRoute]) -> None:
    cur.executemany(
        """INSERT INTO route_app.suggested_routes
           (request_id, route_id, rank, shown, fuzzy_s, final_score, score_breakdown, ranker_input)
           VALUES (%s, %s, %s, %s, %s, %s, %s::jsonb, %s::jsonb)""",
        [(str(request_id), r.route_id, r.rank, r.shown, r.fuzzy_s, r.final_score, json.dumps(r.breakdown),
          json.dumps(r.ranker_input, allow_nan=False)) for r in ranked])


def find_suggestion(cur, request_id) -> SuggestionRow | None:
    cur.execute(
        """SELECT request_id, user_id, route_type, goal_type, goal_value, target_distance_m, weight_kg,
                  assumed_speed_kmh, weather, scoring_mode, model_version, preferences
           FROM route_app.suggestions WHERE request_id = %s""", (str(request_id),))
    row = cur.fetchone()
    if row is None:
        return None
    return SuggestionRow(row[0], row[1], row[2], row[3], float(row[4]), float(row[5]), _float(row[6]),
                         _float(row[7]), row[8], row[9], row[10], row[11])


def find_shown_routes(cur, request_id) -> list[ShownRouteRow]:
    cur.execute(
        """SELECT gr.route_id, sr.rank, ar.algorithm, gr.distance_m, ST_AsGeoJSON(gr.geom, 7),
                  COALESCE(sr.fuzzy_s, sr.final_score), sr.score_breakdown,
                  CASE WHEN sr.fuzzy_s IS NOT NULL THEN sr.final_score END
           FROM route_app.suggested_routes sr
           JOIN road_network.generated_routes gr ON gr.route_id = sr.route_id
           JOIN road_network.algorithm_runs ar ON ar.run_id = gr.run_id
           WHERE sr.request_id = %s AND sr.shown
           ORDER BY sr.rank""", (str(request_id),))
    return [ShownRouteRow(r[0], r[1], r[2], float(r[3]), json.loads(r[4]), float(r[5]), r[6], _float(r[7]))
            for r in cur.fetchall()]
