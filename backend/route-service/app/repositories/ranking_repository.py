"""Truy vấn cho API admin của bộ xếp hạng (ranker_versions, ranker_jobs) và thống kê gợi ý."""
from datetime import datetime, timedelta, timezone


VERSION_COLUMNS = """version, status, source, ranker, manifest->'alpha', manifest->'n_trees', metrics, trained_on,
                     previous_version, created_at, activated_at"""
JOB_COLUMNS = """id, trigger, status, active_version, model_version, checks, metrics, message, started_at, finished_at"""


def active_version(cur):
    cur.execute(f"SELECT {VERSION_COLUMNS} FROM route_app.ranker_versions WHERE status = 'ACTIVE'")
    return cur.fetchone()


def versions(cur, page: int, size: int):
    cur.execute("SELECT count(*) FROM route_app.ranker_versions")
    total = cur.fetchone()[0]
    cur.execute(f"""SELECT {VERSION_COLUMNS} FROM route_app.ranker_versions
                    ORDER BY created_at DESC, version LIMIT %s OFFSET %s""", (size, page * size))
    return total, cur.fetchall()


def latest_job(cur):
    cur.execute(f"SELECT {JOB_COLUMNS} FROM route_app.ranker_jobs ORDER BY started_at DESC LIMIT 1")
    return cur.fetchone()


def jobs(cur, page: int, size: int):
    cur.execute("SELECT count(*) FROM route_app.ranker_jobs")
    total = cur.fetchone()[0]
    cur.execute(f"""SELECT {JOB_COLUMNS} FROM route_app.ranker_jobs
                    ORDER BY started_at DESC, id LIMIT %s OFFSET %s""", (size, page * size))
    return total, cur.fetchall()


def valid_feedback_count(cur) -> int:
    """Lượt dùng được để huấn luyện lại (như app/ml/retrain.VALID_FEEDBACK_SQL, một lượt mỗi lần gợi ý)."""
    cur.execute("""SELECT count(DISTINCT f.request_id) FROM route_app.route_feedback f
                   JOIN route_app.suggested_routes sr ON sr.request_id = f.request_id AND sr.route_id = f.route_id
                   WHERE f.counted AND sr.shown AND sr.ranker_input IS NOT NULL""")
    return cur.fetchone()[0]


def statistics(cur, days: int) -> dict:
    since = datetime.now(timezone.utc) - timedelta(days=days)
    cur.execute("""SELECT route_type, count(*) FROM route_app.suggestions WHERE created_at >= %s GROUP BY route_type""",
                (since,))
    by_type = {"LOOP": 0, "ONE_WAY": 0}
    by_type.update({r[0]: r[1] for r in cur.fetchall()})
    cur.execute("""SELECT count(*), avg(elapsed_ms), percentile_cont(0.95) WITHIN GROUP (ORDER BY elapsed_ms),
                          count(*) FILTER (WHERE EXISTS (SELECT 1 FROM route_app.route_selections sel
                                                         WHERE sel.request_id = s.request_id))
                   FROM route_app.suggestions s WHERE created_at >= %s""", (since,))
    total, avg_ms, p95_ms, with_selection = cur.fetchone()
    cur.execute("""SELECT count(*), count(*) FILTER (WHERE sr.rank = 1)
                   FROM route_app.route_selections sel
                   JOIN route_app.suggestions s ON s.request_id = sel.request_id
                   LEFT JOIN route_app.suggested_routes sr ON sr.request_id = sel.request_id AND sr.route_id = sel.route_id
                   WHERE s.created_at >= %s""", (since,))
    selections, rank1 = cur.fetchone()
    cur.execute("""SELECT avg(f.rating), count(*) FROM route_app.route_feedback f
                   JOIN route_app.suggestions s ON s.request_id = f.request_id WHERE s.created_at >= %s""", (since,))
    avg_rating, ratings = cur.fetchone()
    cur.execute("""SELECT tag, count(*) FROM route_app.route_feedback f
                   JOIN route_app.suggestions s ON s.request_id = f.request_id
                   CROSS JOIN LATERAL unnest(f.tags) AS tag
                   WHERE s.created_at >= %s GROUP BY tag ORDER BY count(*) DESC, tag""", (since,))
    tags = {r[0]: r[1] for r in cur.fetchall()}
    return {
        "days": days,
        "suggestions": total,
        "suggestions_by_route_type": by_type,
        "average_elapsed_ms": None if avg_ms is None else round(float(avg_ms), 1),
        "p95_elapsed_ms": None if p95_ms is None else round(float(p95_ms), 1),
        "selection_rate": round(with_selection / total, 4) if total else None,
        "selections": selections,
        "rank1_selection_rate": round(rank1 / selections, 4) if selections else None,
        "ratings": ratings,
        "average_rating": None if avg_rating is None else round(float(avg_rating), 2),
        "tag_distribution": tags,
    }
