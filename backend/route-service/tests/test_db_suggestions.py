"""Cần PostgreSQL đã nạp road_network (DATABASE_URL). Chạy cả app (lifespan: nạp đồ thị, process pool)."""
import os
import time
import uuid

import pytest

pytestmark = pytest.mark.db

LAT, LON = 20.9365631, 105.7014037
USER = {"X-User-Id": str(uuid.uuid4()), "X-User-Role": "USER"}
# Lần gợi ý do test tạo: xóa khi xong, để lượt "chọn tuyến" giả không lẫn vào nhãn thật khi huấn luyện mô hình
CREATED: list[str] = []


def _delete_created() -> None:
    import psycopg
    if not CREATED:
        return
    with psycopg.connect(os.environ["DATABASE_URL"]) as conn:
        # route_selections, route_feedback không cascade; còn lại xóa theo route_requests
        for table in ("route_app.route_feedback", "route_app.route_selections", "road_network.route_requests"):
            conn.execute(f"DELETE FROM {table} WHERE request_id = ANY(%s::uuid[])", (CREATED,))
        conn.commit()
    CREATED.clear()


@pytest.fixture(scope="module")
def client():
    from fastapi.testclient import TestClient
    from app.core.config import get_settings
    from app.main import create_app

    # Không gọi OpenWeather thật trong test; User/Running không chạy thì cân nặng None, tốc độ 8 km/h
    os.environ["OPENWEATHER_API_KEY"] = ""
    # Không cần Kafka và lịch huấn luyện để thử gợi ý
    os.environ["KAFKA_ENABLED"] = "false"
    os.environ["SCHEDULER_ENABLED"] = "false"
    os.environ.setdefault("USER_SERVICE_URL", "http://127.0.0.1:9")
    os.environ.setdefault("RUNNING_SERVICE_URL", "http://127.0.0.1:9")
    get_settings.cache_clear()
    try:
        with TestClient(create_app()) as c:
            yield c
    finally:
        get_settings.cache_clear()
        _delete_created()


def suggest(client, route_type, goal):
    body = {"latitude": LAT, "longitude": LON, "routeType": route_type, "goalType": "DISTANCE", "goalValue": goal}
    began = time.monotonic()
    r = client.post("/api/v1/routes/suggestions", json=body, headers=USER)
    elapsed = time.monotonic() - began
    if r.status_code == 200:
        CREATED.append(r.json()["result"]["requestId"])
    return r, elapsed


def test_loop_5km_returns_five_routes_in_time(client):
    """v28 dùng hết ngân sách mỗi thuật toán để gom pool ứng viên: thời gian ≈ chuẩn bị (đồ thị con + select_start,
    ~1,5 s) + ROUTE_ALGO_TIME_LIMIT_S + lưu/đặc trưng/xếp hạng (~0,5 s)."""
    from app.core.config import get_settings
    budget = get_settings().route_algo_time_limit_s + 2.5
    r, elapsed = suggest(client, "LOOP", 5000)
    assert r.status_code == 200, r.text
    result = r.json()["result"]
    features = result["routes"]["features"]
    assert len(features) == 5
    assert elapsed <= budget
    ranks = [f["properties"]["rank"] for f in features]
    assert ranks == [1, 2, 3, 4, 5]
    # rank theo điểm core_B; score là Fuzzy S (0–1) để giải thích
    ranking = [f["properties"]["rankingScore"] for f in features]
    assert ranking == sorted(ranking, reverse=True)
    assert all(0 <= f["properties"]["score"] <= 1 for f in features)
    assert result["scoringMode"] == "CORE_B"
    for f in features:
        breakdown = f["properties"]["scoreBreakdown"]
        assert {"distanceMatch", "fewIntersections", "fewMajorRoads", "greenBlue"} <= set(breakdown)
        assert "fewTurns" not in breakdown          # không khai báo "muốn ít rẽ"
    for f in features:
        coords = f["geometry"]["coordinates"]
        assert coords[0] == coords[-1]  # tuyến vòng
        assert 4500 <= f["properties"]["distanceM"] <= 5500
        assert f["properties"]["algorithm"] in ("A1", "A2")
    # API 2 trả lại đúng kết quả
    again = client.get(f"/api/v1/routes/suggestions/{result['requestId']}", headers=USER).json()["result"]
    assert again == result
    other = {"X-User-Id": str(uuid.uuid4()), "X-User-Role": "USER"}
    assert client.get(f"/api/v1/routes/suggestions/{result['requestId']}", headers=other).json()["code"] == 8005


def test_one_way_3km_returns_routes(client):
    r, _ = suggest(client, "ONE_WAY", 3000)
    assert r.status_code == 200, r.text
    features = r.json()["result"]["routes"]["features"]
    assert features
    for f in features:
        props = f["properties"]
        assert props["algorithm"] == "OW1"
        assert props["startPoint"] != props["endPoint"]
        assert 2400 <= props["distanceM"] <= 3600


def test_out_of_coverage(client):
    body = {"latitude": 10.7769, "longitude": 106.7009, "routeType": "LOOP", "goalType": "DISTANCE",
            "goalValue": 5000}
    r = client.post("/api/v1/routes/suggestions", json=body, headers=USER)
    assert r.status_code == 422 and r.json()["code"] == 8001


def test_internal_route_and_selection(client):
    r, _ = suggest(client, "LOOP", 3000)
    route_id = r.json()["result"]["routes"]["features"][0]["properties"]["routeId"]
    token = {"X-Internal-Token": os.environ.get("INTERNAL_API_TOKEN", "test-internal-token")}
    info = client.get(f"/internal/routes/{route_id}", headers=token).json()["result"]
    assert info["routeType"] == "LOOP" and info["geometry"]["type"] == "LineString"
    run = str(uuid.uuid4())
    body = {"runId": run, "userId": USER["X-User-Id"]}
    assert client.post(f"/internal/routes/{route_id}/selections", json=body, headers=token).json()["code"] == 1000
    assert client.post(f"/internal/routes/{route_id}/selections", json=body, headers=token).json()["code"] == 1000
    other = r.json()["result"]["routes"]["features"][1]["properties"]["routeId"]
    assert client.post(f"/internal/routes/{other}/selections", json=body, headers=token).json()["code"] == 8007
    assert client.get(f"/api/v1/routes/{route_id}", headers=USER).json()["result"]["properties"]["rank"] == 1


def _snapshot(request_id):
    import psycopg
    with psycopg.connect(os.environ["DATABASE_URL"]) as conn:
        suggestion = conn.execute("""SELECT s.scoring_mode, s.model_version, s.preferences, rr.request_source
                                     FROM route_app.suggestions s
                                     JOIN road_network.route_requests rr ON rr.request_id = s.request_id
                                     WHERE s.request_id = %s""", (request_id,)).fetchone()
        routes = conn.execute("""SELECT sr.rank, sr.shown, sr.fuzzy_s, sr.final_score, sr.ranker_input,
                                        cf.crossings_per_km, ar.algorithm_version, gr.route_metadata
                                 FROM route_app.suggested_routes sr
                                 JOIN road_network.generated_routes gr ON gr.route_id = sr.route_id
                                 JOIN road_network.algorithm_runs ar ON ar.run_id = gr.run_id
                                 LEFT JOIN road_network.route_context_features cf ON cf.route_id = sr.route_id
                                 WHERE sr.request_id = %s ORDER BY sr.rank""", (request_id,)).fetchall()
    return suggestion, routes


def test_ranking_snapshot_is_stored(client):
    body = {"latitude": LAT, "longitude": LON, "routeType": "LOOP", "goalType": "DISTANCE", "goalValue": 4000,
            "preferences": {"avoidBusyRoads": True}}
    r = client.post("/api/v1/routes/suggestions", json=body, headers=USER)
    assert r.status_code == 200, r.text
    request_id = r.json()["result"]["requestId"]
    CREATED.append(request_id)
    (mode, version, prefs, source), routes = _snapshot(request_id)
    assert mode == "CORE_B" and version.startswith("core_B-") and source == "APP"
    assert prefs == {"prefer_fewer_turns": None, "prefer_low_intersections": None, "avoid_busy_roads": True}
    assert 5 <= len(routes) <= 10 and [x[0] for x in routes] == list(range(1, len(routes) + 1))
    assert sum(x[1] for x in routes) == 5
    from app.ml.ranker_input import INPUT_COLUMNS
    for rank, shown, fuzzy_s, final, snapshot, crossings, algo_version, metadata in routes:
        assert set(snapshot) == set(INPUT_COLUMNS)
        assert snapshot["user_avoid_busy_roads"] is True and snapshot["user_prefer_fewer_turns"] is None
        assert crossings is not None and snapshot["route_crossings_per_km"] == pytest.approx(crossings)
        assert 0 <= fuzzy_s <= 1
        assert algo_version in ("A1V28", "A2V28")
        assert metadata["generation_policy"]["version"] == "v28-3"
    # ảnh chụp tái lập đúng điểm đã lưu
    from app.ml import ranker_input as RI
    from app.ml.ranker_registry import RankerRegistry, score
    scored = score(RankerRegistry().load_baseline_only(),
                   RI.frame([x[4] for x in routes], [str(i) for i in range(len(routes))]))
    assert list(scored.scores) == pytest.approx([x[3] for x in routes], abs=1e-6)


def test_admin_ranker_status_and_job_skips_below_thresholds(client):
    admin = {"X-User-Id": str(uuid.uuid4()), "X-User-Role": "ADMIN"}
    status = client.get("/api/v1/admin/routes/ranker", headers=admin).json()["result"]
    assert status["active"]["ranker"] == "core_B" and status["loadedVersion"] == status["active"]["version"]
    assert status["thresholds"]["min_new_feedback"] == 100
    assert client.get("/api/v1/admin/routes/ranker", headers=USER).json()["code"] == 1003
    started = client.post("/api/v1/admin/routes/ranker/jobs", headers=admin)
    assert started.status_code == 202
    job_id = started.json()["result"]["jobId"]
    deadline = time.monotonic() + 60
    while time.monotonic() < deadline:
        jobs = client.get("/api/v1/admin/routes/ranker/jobs", headers=admin).json()["result"]["items"]
        job = next(j for j in jobs if j["id"] == job_id)
        if job["status"] != "RUNNING":
            break
        time.sleep(0.5)
    assert job["status"] == "SKIPPED", job
    assert job["checks"]["new_feedback"]["ok"] is False
    assert job["activeVersion"] == status["active"]["version"]


def test_rollback_returns_to_previous_version(client, tmp_path):
    """Bản huấn luyện lại (giả) đang chạy → rollback về gói của nhóm; gói của nhóm không rollback được nữa (8011)."""
    import json
    import psycopg
    from app.core.config import RankerSettings
    from app.ml import retrain as R
    from app.ml.ranker_registry import DEFAULT_BASELINE_DIR, read_manifest
    from ranking.scorer import RouteRanker
    from tests.test_retrain import app_feedback

    admin = {"X-User-Id": str(uuid.uuid4()), "X-User-Role": "ADMIN"}
    baseline = client.get("/api/v1/admin/routes/ranker", headers=admin).json()["result"]["active"]["version"]
    active = RouteRanker.load(DEFAULT_BASELINE_DIR)
    fb, shown = app_feedback()
    out = R.train_and_compare(R.load_survey(), R.build_real_groups(fb, shown, 0.9), active, RankerSettings())
    version = "core_B-rtest" + uuid.uuid4().hex[:8]
    path, manifest = R.write_version(tmp_path, version, out.model, active, read_manifest(DEFAULT_BASELINE_DIR), out)
    with psycopg.connect(os.environ["DATABASE_URL"]) as conn:
        conn.execute("UPDATE route_app.ranker_versions SET status = 'RETIRED' WHERE status = 'ACTIVE'")
        conn.execute("""INSERT INTO route_app.ranker_versions (version, status, source, ranker, artifact_dir, manifest,
                        previous_version, activated_at) VALUES (%s, 'ACTIVE', 'RETRAINED', 'core_B', %s, %s::jsonb, %s,
                        now())""", (version, str(path), json.dumps(manifest), baseline))
        conn.commit()
    try:
        client.app.state.ranker_jobs.reload()
        status = client.get("/api/v1/admin/routes/ranker", headers=admin).json()["result"]
        assert status["loadedVersion"] == version and status["rollbackTo"] == baseline
        r = client.post("/api/v1/admin/routes/ranker/rollback", headers=admin).json()
        assert r["code"] == 1000 and r["result"]["loadedVersion"] == baseline
        assert r["result"]["active"]["source"] == "BASELINE"
        again = client.post("/api/v1/admin/routes/ranker/rollback", headers=admin)
        assert again.status_code == 409 and again.json()["code"] == 8011
    finally:
        with psycopg.connect(os.environ["DATABASE_URL"]) as conn:
            conn.execute("UPDATE route_app.ranker_versions SET status = 'ACTIVE', activated_at = now() "
                         "WHERE version = %s AND NOT EXISTS (SELECT 1 FROM route_app.ranker_versions "
                         "WHERE status = 'ACTIVE')", (baseline,))
            conn.execute("DELETE FROM route_app.ranker_versions WHERE version = %s", (version,))
            conn.commit()
        client.app.state.ranker_jobs.reload()
