"""Xử lý event từ các service Java. Mỗi event một transaction; processed_events ghi cùng transaction để giao lại
(Kafka giao ít nhất một lần) không xử lý trùng."""
import logging
from datetime import datetime

log = logging.getLogger(__name__)

RUN_RATED = "run.rated"
USER_DELETED = "auth.user-deleted"
TOPICS = (RUN_RATED, USER_DELETED)
ANONYMOUS_USER = "00000000-0000-0000-0000-000000000000"


def _instant(value) -> datetime:
    if isinstance(value, (int, float)):
        # Jackson có thể ghi Instant dạng số giây
        from datetime import timezone
        return datetime.fromtimestamp(value, timezone.utc)
    return datetime.fromisoformat(str(value).replace("Z", "+00:00"))


def handle(conn, topic: str, envelope: dict) -> bool:
    """Trả False nếu event đã xử lý trước đó. Lỗi thì ném ra để consumer thử lại / chuyển DLT."""
    event_id = envelope.get("eventId")
    if not event_id:
        log.warning("Ignoring %s message without eventId", topic)
        return False
    with conn.cursor() as cur:
        cur.execute("""INSERT INTO route_app.processed_events (event_id, topic) VALUES (%s, %s)
                       ON CONFLICT (event_id) DO NOTHING""", (str(event_id), topic))
        if cur.rowcount == 0:
            conn.rollback()
            log.debug("Skipping duplicate event %s on %s", event_id, topic)
            return False
        payload = envelope.get("payload") or {}
        if topic == RUN_RATED:
            _run_rated(cur, payload)
        elif topic == USER_DELETED:
            _user_deleted(cur, payload)
    conn.commit()
    return True


def _run_rated(cur, p: dict) -> None:
    route_id, request_id = p.get("routeId"), p.get("routeRequestId")
    cur.execute("""SELECT EXISTS (SELECT 1 FROM road_network.generated_routes WHERE route_id = %s),
                          EXISTS (SELECT 1 FROM route_app.suggestions WHERE request_id = %s)""",
                (route_id, request_id))
    route_ok, request_ok = cur.fetchone()
    if not route_ok or not request_ok:
        # Tuyến từ nơi khác hoặc dữ liệu đã xóa: không dùng được để huấn luyện, chỉ đánh dấu đã xử lý
        log.warning("run.rated for run %s ignored: route %s exists=%s, suggestion %s exists=%s",
                    p.get("runId"), route_id, route_ok, request_id, request_ok)
        return
    completion = p.get("completionRatio")
    completion = 0.0 if completion is None else min(1.0, max(0.0, float(completion)))
    # Running phát một bản mỗi lần sửa đánh giá: chỉ ghi đè khi bản đến mới hơn (đến trễ/thứ tự đảo thì bỏ)
    cur.execute(
        """INSERT INTO route_app.route_feedback
           (run_id, route_id, request_id, user_id, rating, tags, completion_ratio, counted, distance_m, rated_at)
           VALUES (%s, %s, %s, %s, %s, %s, %s, %s, %s, %s)
           ON CONFLICT (run_id) DO UPDATE SET
               route_id = EXCLUDED.route_id, request_id = EXCLUDED.request_id, rating = EXCLUDED.rating,
               tags = EXCLUDED.tags, completion_ratio = EXCLUDED.completion_ratio, counted = EXCLUDED.counted,
               distance_m = EXCLUDED.distance_m, rated_at = EXCLUDED.rated_at, updated_at = now()
           WHERE route_app.route_feedback.rated_at < EXCLUDED.rated_at""",
        (p["runId"], route_id, request_id, p["userId"], int(p["rating"]), list(p.get("tags") or []), completion,
         bool(p.get("counted")), max(0, int(p.get("distanceMeters") or 0)), _instant(p["ratedAt"])))
    log.info("Feedback for run %s: rating %s on route %s", p["runId"], p["rating"], route_id)


def _user_deleted(cur, p: dict) -> None:
    """Ẩn danh thay vì xóa: dữ liệu tuyến và phản hồi vẫn dùng được để huấn luyện."""
    user_id = p.get("userId")
    if not user_id:
        return
    counts = []
    for table in ("route_app.suggestions", "route_app.route_selections", "route_app.route_feedback"):
        cur.execute(f"UPDATE {table} SET user_id = %s WHERE user_id = %s", (ANONYMOUS_USER, user_id))
        counts.append(cur.rowcount)
    log.info("Anonymised deleted user %s: suggestions=%d selections=%d feedback=%d", user_id, *counts)
