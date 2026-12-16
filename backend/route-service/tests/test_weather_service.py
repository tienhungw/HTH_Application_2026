from datetime import datetime, timezone

from app.clients.openweather_client import OpenWeatherError
from app.core.config import Settings
from app.services.weather_service import WeatherService, cell_of, is_dark_by_clock, parse_snapshot

WEATHER = {
    "weather": [{"main": "Rain", "description": "mưa nhẹ"}],
    "main": {"temp": 27.5, "feels_like": 30.1, "humidity": 84},
    "wind": {"speed": 3.2},
    "rain": {"1h": 0.6},
    "clouds": {"all": 75},
    "dt": 1_761_980_000,
    "sys": {"sunrise": 1_761_950_000, "sunset": 1_761_992_000},
}
AIR = {"list": [{"main": {"aqi": 4}, "components": {"pm2_5": 61.2}}]}


class FakeRedis:
    def __init__(self):
        self.data = {}
        self.ttl = {}

    async def get(self, key):
        return self.data.get(key)

    async def set(self, key, value, ex=None):
        self.data[key] = value
        self.ttl[key] = ex


class FakeClient:
    def __init__(self, fail=False, enabled=True):
        self.calls = 0
        self.fail = fail
        self.enabled = enabled

    async def current(self, lat, lon):
        self.calls += 1
        if self.fail:
            raise OpenWeatherError("weather: ConnectTimeout")
        return WEATHER, AIR


def service(client, redis=None):
    return WeatherService(client, redis if redis is not None else FakeRedis(), Settings(openweather_api_key="x"))


def test_parse_snapshot():
    s = parse_snapshot(WEATHER, AIR)
    assert s.temperature_c == 27.5 and s.rain_1h_mm == 0.6 and s.condition == "Rain"
    assert s.aqi == 4 and s.pm25 == 61.2 and s.is_dark is False and s.source == "OPENWEATHER"
    assert s.observed_at.endswith("Z")
    dry = parse_snapshot({**WEATHER, "rain": None, "dt": 1_761_995_000}, AIR)
    assert dry.rain_1h_mm == 0.0 and dry.is_dark is True


async def test_second_call_uses_cache_without_api():
    client, redis = FakeClient(), FakeRedis()
    svc = service(client, redis)
    first = await svc.current(20.9365, 105.7014)
    second = await svc.current(20.9399, 105.7049)  # cùng ô 0.05°
    assert first.source == "OPENWEATHER" and second.source == "CACHE"
    assert client.calls == 1
    assert second.temperature_c == 27.5
    assert redis.ttl["route:weather:20.9:105.7"] == 900


async def test_api_error_returns_unavailable_without_raising():
    svc = service(FakeClient(fail=True))
    snapshot = await svc.current(20.93, 105.70)
    assert snapshot.source == "UNAVAILABLE"
    assert snapshot.temperature_c is None and snapshot.aqi is None
    assert isinstance(snapshot.is_dark, bool)


async def test_no_api_key_returns_unavailable():
    client = FakeClient(enabled=False)
    snapshot = await service(client).current(20.93, 105.70)
    assert snapshot.source == "UNAVAILABLE" and client.calls == 0


async def test_redis_failure_still_calls_api():
    class BrokenRedis:
        async def get(self, key):
            raise ConnectionError("down")

        async def set(self, key, value, ex=None):
            raise ConnectionError("down")

    client = FakeClient()
    snapshot = await service(client, BrokenRedis()).current(20.93, 105.70)
    assert snapshot.source == "OPENWEATHER" and client.calls == 1


def test_cell_and_clock_darkness():
    assert cell_of(20.9365631, 0.05) == 20.9
    assert cell_of(105.7014037, 0.05) == 105.7
    assert cell_of(20.95, 0.05) == 20.95
    tz = "Asia/Ho_Chi_Minh"
    assert is_dark_by_clock(datetime(2026, 11, 1, 22, 0, tzinfo=timezone.utc), tz)  # 5:00 sáng
    assert not is_dark_by_clock(datetime(2026, 11, 1, 3, 0, tzinfo=timezone.utc), tz)  # 10:00
    assert is_dark_by_clock(datetime(2026, 11, 1, 11, 45, tzinfo=timezone.utc), tz)  # 18:45
