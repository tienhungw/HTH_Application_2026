"""Hợp đồng API chung: ApiResponse, 1001 validation, 1002 thiếu X-User-Id, 1007 token nội bộ."""
import uuid

import pytest
from fastapi.testclient import TestClient

from app.core.errors import AppException, ErrorCode
from app.main import create_app
from app.schemas.responses import WeatherSnapshot

USER = {"X-User-Id": str(uuid.uuid4()), "X-User-Role": "USER"}
INTERNAL = {"X-Internal-Token": "test-internal-token"}


class FakeWeather:
    async def current(self, lat, lon):
        return WeatherSnapshot(temperature_c=28.0, source="CACHE", is_dark=False)


class FakeSuggestions:
    def __init__(self):
        self.calls = []

    async def suggest(self, user, req):
        self.calls.append(req)
        raise AppException(ErrorCode.OUT_OF_COVERAGE)

    async def get_suggestion(self, user, request_id):
        raise AppException(ErrorCode.SUGGESTION_NOT_FOUND)

    async def get_internal_route(self, route_id):
        raise AppException(ErrorCode.ROUTE_NOT_FOUND)

    async def select_route(self, route_id, req):
        raise AppException(ErrorCode.ROUTE_ALREADY_SELECTED)


@pytest.fixture
def client():
    app = create_app(with_lifespan=False)
    app.state.weather_service = FakeWeather()
    app.state.suggestion_service = FakeSuggestions()
    with TestClient(app, raise_server_exceptions=False) as c:
        yield c


def body(**overrides):
    return {"latitude": 20.9365631, "longitude": 105.7014037, "routeType": "LOOP", "goalType": "DISTANCE",
            "goalValue": 5000, **overrides}


def assert_envelope(data, code):
    assert data["code"] == code
    assert isinstance(data["message"], str) and data["message"]
    assert "result" in data
    assert data["timestamp"].endswith("Z")


def test_validation_error_uses_api_response(client):
    r = client.post("/api/v1/routes/suggestions", json=body(latitude=95, routeType="ZIGZAG"), headers=USER)
    assert r.status_code == 400
    data = r.json()
    assert_envelope(data, 1001)
    assert set(data["errors"]) == {"latitude", "routeType"}
    assert data["errors"]["latitude"] == "Phải nhỏ hơn hoặc bằng 90"


def test_validation_messages_follow_accept_language(client):
    r = client.post("/api/v1/routes/suggestions", json=body(goalValue=500),
                    headers={**USER, "Accept-Language": "en-US,en;q=0.9"})
    data = r.json()
    assert data["message"] == "Invalid request data"
    assert data["errors"]["goalValue"] == "Distance goal must be between 1000 and 30000 metres"


def test_calorie_goal_range(client):
    r = client.post("/api/v1/routes/suggestions", json=body(goalType="CALORIES", goalValue=4000), headers=USER)
    assert r.status_code == 400
    assert r.json()["errors"]["goalValue"] == "Lượng calo mục tiêu phải từ 50 đến 3000 kcal"


def test_missing_body_field(client):
    r = client.post("/api/v1/routes/suggestions", json={"latitude": 20.9}, headers=USER)
    assert r.status_code == 400
    assert r.json()["errors"]["longitude"] == "Trường này là bắt buộc"


def test_missing_user_header_is_unauthenticated(client):
    r = client.post("/api/v1/routes/suggestions", json=body())
    assert r.status_code == 401
    assert_envelope(r.json(), 1002)
    r = client.get("/api/v1/routes/weather?latitude=20.9&longitude=105.7", headers={"X-User-Id": "not-a-uuid",
                                                                                    "X-User-Role": "USER"})
    assert r.json()["code"] == 1002


def test_app_error_codes_and_http_status(client):
    r = client.post("/api/v1/routes/suggestions", json=body(), headers=USER)
    assert r.status_code == 422
    assert_envelope(r.json(), 8001)
    assert r.json()["message"] == "Vị trí nằm ngoài khu vực có dữ liệu bản đồ"
    r = client.get(f"/api/v1/routes/suggestions/{uuid.uuid4()}", headers={**USER, "Accept-Language": "en"})
    assert r.status_code == 404 and r.json()["code"] == 8005 and r.json()["message"] == "Suggestion not found"


def test_weather_success_envelope(client):
    r = client.get("/api/v1/routes/weather?latitude=20.93&longitude=105.70", headers=USER)
    assert r.status_code == 200
    data = r.json()
    assert_envelope(data, 1000)
    assert "errors" not in data
    assert data["result"]["source"] == "CACHE"
    assert data["result"]["temperatureC"] == 28.0
    assert data["result"]["aqi"] is None  # giữ trường null


def test_internal_requires_token(client):
    route = uuid.uuid4()
    r = client.get(f"/internal/routes/{route}")
    assert r.status_code == 401 and r.json()["code"] == 1007
    r = client.get(f"/internal/routes/{route}", headers={"X-Internal-Token": "wrong"})
    assert r.json()["code"] == 1007
    r = client.get(f"/internal/routes/{route}", headers=INTERNAL)
    assert r.status_code == 404 and r.json()["code"] == 8006


def test_internal_selection(client):
    r = client.post(f"/internal/routes/{uuid.uuid4()}/selections", headers=INTERNAL,
                    json={"runId": str(uuid.uuid4()), "userId": str(uuid.uuid4())})
    assert r.status_code == 409 and r.json()["code"] == 8007
    r = client.post(f"/internal/routes/{uuid.uuid4()}/selections", headers=INTERNAL, json={"runId": "x"})
    assert r.json()["code"] == 1001 and set(r.json()["errors"]) == {"runId", "userId"}


def test_unknown_path_and_bad_uuid(client):
    r = client.get("/api/v1/unknown", headers=USER)
    assert r.status_code == 404 and r.json()["code"] == 1004
    r = client.get("/api/v1/routes/not-a-uuid", headers=USER)
    assert r.status_code == 400 and r.json()["errors"]["routeId"] == "Phải là UUID hợp lệ"


def test_openapi_has_vietnamese_descriptions(client):
    paths = client.get("/openapi.json").json()["paths"]
    assert "/api/v1/routes/suggestions" in paths
    assert paths["/api/v1/routes/suggestions"]["post"]["summary"] == "Gợi ý tuyến chạy"
    for path in paths.values():
        for op in path.values():
            assert op.get("summary") and op.get("description")


def test_health_down_without_dependencies(client):
    r = client.get("/health")
    assert r.status_code == 503 and r.json()["status"] == "DOWN"
