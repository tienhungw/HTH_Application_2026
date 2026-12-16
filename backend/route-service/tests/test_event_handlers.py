"""run.rated và auth.user-deleted trên database thật (cần một lần gợi ý có sẵn). Mọi thay đổi được dọn sau test."""
import os
import uuid

import pytest

from app.events import handlers

pytestmark = pytest.mark.db


@pytest.fixture
def conn():
    import psycopg
    with psycopg.connect(os.environ["DATABASE_URL"]) as c:
        yield c


@pytest.fixture
def suggestion(conn):
    """Một lần gợi ý tạm trên một lần sinh tuyến có sẵn của nhóm (chưa thuộc lần gợi ý nào); xóa khi xong."""
    user_id = str(uuid.uuid4())
    with conn.cursor() as cur:
        cur.execute("""SELECT gr.request_id::text, gr.route_id::text FROM road_network.generated_routes gr
                       WHERE NOT EXISTS (SELECT 1 FROM route_app.suggestions s WHERE s.request_id = gr.request_id)
                       LIMIT 1""")
        row = cur.fetchone()
        if row is None:
            pytest.skip("Không có tuyến sinh sẵn nào trong database")
        request_id, route_id = row
        cur.execute("""INSERT INTO route_app.suggestions (request_id, user_id, route_type, goal_type, goal_value,
                           target_distance_m, origin_lat, origin_lng, weather, elapsed_ms)
                       VALUES (%s, %s, 'LOOP', 'DISTANCE', 5000, 5000, 20.97, 105.78, '{}'::jsonb, 1)""",
                    (request_id, user_id))
        cur.execute("""INSERT INTO route_app.suggested_routes (request_id, route_id, rank, shown, rule_score,
                           final_score, score_breakdown) VALUES (%s, %s, 1, true, 0.5, 0.5, '{}'::jsonb)""",
                    (request_id, route_id))
    conn.commit()
    try:
        yield request_id, route_id, user_id
    finally:
        conn.rollback()
        with conn.cursor() as cur:
            for table in ("route_app.route_feedback", "route_app.route_selections", "route_app.suggestions"):
                cur.execute(f"DELETE FROM {table} WHERE request_id = %s", (request_id,))
        conn.commit()


def envelope(payload, topic=handlers.RUN_RATED, event_id=None):
    return {"eventId": event_id or str(uuid.uuid4()), "eventType": topic, "version": 1, "payload": payload}


def feedback(conn, run_id):
    with conn.cursor() as cur:
        cur.execute("SELECT rating, tags, rated_at FROM route_app.route_feedback WHERE run_id = %s", (run_id,))
        return cur.fetchone()


def cleanup(conn, run_id, event_ids):
    with conn.cursor() as cur:
        cur.execute("DELETE FROM route_app.route_feedback WHERE run_id = %s", (run_id,))
        cur.execute("DELETE FROM route_app.processed_events WHERE event_id = ANY(%s)", (event_ids,))
    conn.commit()


def test_run_rated_redelivery_and_older_rating(conn, suggestion):
    request_id, route_id, user_id = suggestion
    run_id = str(uuid.uuid4())
    base = {"runId": run_id, "userId": user_id, "routeId": route_id, "routeRequestId": request_id, "tags": ["SAFE"],
            "completionRatio": 0.95, "counted": True, "distanceMeters": 4900}
    first = envelope({**base, "rating": 4, "ratedAt": "2026-11-01T10:00:00Z"})
    newer = envelope({**base, "rating": 5, "tags": ["SCENIC"], "ratedAt": "2026-11-01T11:00:00Z"})
    older = envelope({**base, "rating": 1, "ratedAt": "2026-11-01T09:00:00Z"})
    try:
        assert handlers.handle(conn, handlers.RUN_RATED, first) is True
        assert handlers.handle(conn, handlers.RUN_RATED, first) is False        # giao lại: bỏ qua
        handlers.handle(conn, handlers.RUN_RATED, newer)
        handlers.handle(conn, handlers.RUN_RATED, older)                         # cũ hơn: không ghi đè
        rating, tags, _ = feedback(conn, run_id)
        assert rating == 5 and tags == ["SCENIC"]
        with conn.cursor() as cur:
            cur.execute("SELECT count(*) FROM route_app.route_feedback WHERE run_id = %s", (run_id,))
            assert cur.fetchone()[0] == 1
    finally:
        cleanup(conn, run_id, [first["eventId"], newer["eventId"], older["eventId"]])


def test_run_rated_unknown_route_is_only_marked_processed(conn, suggestion):
    request_id, _, user_id = suggestion
    run_id = str(uuid.uuid4())
    event = envelope({"runId": run_id, "userId": user_id, "routeId": str(uuid.uuid4()), "routeRequestId": request_id,
                      "rating": 3, "tags": [], "completionRatio": 1, "counted": True, "distanceMeters": 1,
                      "ratedAt": "2026-11-01T10:00:00Z"})
    try:
        assert handlers.handle(conn, handlers.RUN_RATED, event) is True
        assert feedback(conn, run_id) is None
    finally:
        cleanup(conn, run_id, [event["eventId"]])


OWNED = (("route_app.suggestions", "request_id"), ("route_app.route_selections", "run_id"),
         ("route_app.route_feedback", "run_id"))


def test_user_deleted_anonymises(conn, suggestion):
    request_id, _, user_id = suggestion
    event = envelope({"userId": user_id}, handlers.USER_DELETED)
    # Nhớ đúng các dòng của user này để trả lại (không đụng tới dòng ẩn danh của user đã xóa thật)
    owned = {}
    with conn.cursor() as cur:
        for table, key in OWNED:
            cur.execute(f"SELECT {key} FROM {table} WHERE user_id = %s", (user_id,))
            owned[table] = (key, [r[0] for r in cur.fetchall()])
    try:
        handlers.handle(conn, handlers.USER_DELETED, event)
        with conn.cursor() as cur:
            cur.execute("SELECT user_id::text FROM route_app.suggestions WHERE request_id = %s", (request_id,))
            assert cur.fetchone()[0] == handlers.ANONYMOUS_USER
            cur.execute("SELECT count(*) FROM route_app.suggestions WHERE user_id = %s", (user_id,))
            assert cur.fetchone()[0] == 0
    finally:
        conn.rollback()
        with conn.cursor() as cur:
            for table, (key, ids) in owned.items():
                cur.execute(f"UPDATE {table} SET user_id = %s WHERE {key} = ANY(%s)", (user_id, ids))
            cur.execute("DELETE FROM route_app.processed_events WHERE event_id = %s", (event["eventId"],))
        conn.commit()
