"""Thời tiết cho gợi ý tuyến: cache Redis theo ô 0.05°, TTL 15 phút. Lỗi thì trả UNAVAILABLE, không ném lỗi."""
import json
import logging
import math
from datetime import datetime, timezone
from zoneinfo import ZoneInfo

from app.clients.openweather_client import OpenWeatherClient, OpenWeatherError
from app.schemas.common import iso_utc
from app.schemas.responses import WeatherSnapshot

log = logging.getLogger(__name__)

# Không có dữ liệu mặt trời: coi là tối trước 6:00 hoặc sau 18:30 giờ địa phương
DARK_BEFORE_MIN = 6 * 60
DARK_AFTER_MIN = 18 * 60 + 30


def cell_of(value: float, cell_deg: float) -> float:
    """Làm tròn xuống bội số của ô (20.9365 -> 20.9 với ô 0.05)."""
    return round(math.floor(value / cell_deg + 1e-9) * cell_deg, 4)


def is_dark_by_clock(now: datetime, tz: str) -> bool:
    local = now.astimezone(ZoneInfo(tz))
    minutes = local.hour * 60 + local.minute
    return minutes < DARK_BEFORE_MIN or minutes > DARK_AFTER_MIN


def parse_snapshot(weather: dict, air: dict) -> WeatherSnapshot:
    main = weather.get("main") or {}
    wind = weather.get("wind") or {}
    sky = (weather.get("weather") or [{}])[0]
    sun = weather.get("sys") or {}
    observed = weather.get("dt")
    sunrise, sunset = sun.get("sunrise"), sun.get("sunset")
    is_dark = None
    if observed is not None and sunrise is not None and sunset is not None:
        is_dark = not (sunrise <= observed < sunset)
    air_item = (air.get("list") or [{}])[0]
    return WeatherSnapshot(
        temperature_c=main.get("temp"),
        feels_like_c=main.get("feels_like"),
        humidity_pct=main.get("humidity"),
        wind_speed_ms=wind.get("speed"),
        rain_1h_mm=float((weather.get("rain") or {}).get("1h", 0.0)),
        clouds_pct=(weather.get("clouds") or {}).get("all"),
        condition=sky.get("main"),
        description=sky.get("description"),
        is_dark=is_dark,
        aqi=(air_item.get("main") or {}).get("aqi"),
        pm25=(air_item.get("components") or {}).get("pm2_5"),
        observed_at=iso_utc(datetime.fromtimestamp(observed, timezone.utc)) if observed is not None else None,
        source="OPENWEATHER",
    )


class WeatherService:
    def __init__(self, client: OpenWeatherClient, redis, settings):
        self.client = client
        self.redis = redis
        self.settings = settings

    def cache_key(self, lat: float, lon: float) -> str:
        cell = self.settings.weather_cell_deg
        return f"route:weather:{cell_of(lat, cell)}:{cell_of(lon, cell)}"

    def unavailable(self) -> WeatherSnapshot:
        now = datetime.now(timezone.utc)
        return WeatherSnapshot(is_dark=is_dark_by_clock(now, self.settings.timezone), source="UNAVAILABLE",
                               rain_1h_mm=None)

    async def _cached(self, key: str) -> WeatherSnapshot | None:
        if self.redis is None:
            return None
        try:
            raw = await self.redis.get(key)
        except Exception as exc:  # noqa: BLE001 - Redis lỗi thì gọi thẳng API
            log.warning("Weather cache read failed: %s", type(exc).__name__)
            return None
        if not raw:
            return None
        snapshot = WeatherSnapshot.model_validate(json.loads(raw))
        return snapshot.model_copy(update={"source": "CACHE"})

    async def _store(self, key: str, snapshot: WeatherSnapshot) -> None:
        if self.redis is None:
            return
        try:
            await self.redis.set(key, snapshot.model_dump_json(), ex=self.settings.weather_cache_ttl_s)
        except Exception as exc:  # noqa: BLE001
            log.warning("Weather cache write failed: %s", type(exc).__name__)

    async def current(self, lat: float, lon: float) -> WeatherSnapshot:
        if not self.client.enabled:
            return self.unavailable()
        key = self.cache_key(lat, lon)
        cached = await self._cached(key)
        if cached is not None:
            return cached
        try:
            weather, air = await self.client.current(lat, lon)
            snapshot = parse_snapshot(weather, air)
        except (OpenWeatherError, ValueError, TypeError, KeyError) as exc:
            log.warning("OpenWeather unavailable: %s", exc if isinstance(exc, OpenWeatherError) else type(exc).__name__)
            return self.unavailable()
        if snapshot.is_dark is None:
            snapshot = snapshot.model_copy(update={"is_dark": is_dark_by_clock(datetime.now(timezone.utc),
                                                                               self.settings.timezone)})
        await self._store(key, snapshot)
        return snapshot
