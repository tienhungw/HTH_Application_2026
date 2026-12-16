"""OpenWeatherMap: thời tiết hiện tại và chất lượng không khí. Không bao giờ ghi API key ra log."""
import asyncio
import logging

import httpx

log = logging.getLogger(__name__)


class OpenWeatherError(Exception):
    pass


class OpenWeatherClient:
    def __init__(self, http: httpx.AsyncClient, base_url: str, api_key: str, timeout_s: float):
        self.http = http
        self.base_url = base_url.rstrip("/")
        self._api_key = api_key
        self.timeout_s = timeout_s

    @property
    def enabled(self) -> bool:
        return bool(self._api_key)

    async def _get(self, path: str, params: dict) -> dict:
        try:
            response = await self.http.get(f"{self.base_url}/{path}", params={**params, "appid": self._api_key},
                                           timeout=self.timeout_s)
        except httpx.HTTPError as exc:
            # str(exc) có thể chứa URL kèm appid: chỉ ghi tên lỗi
            raise OpenWeatherError(f"{path}: {type(exc).__name__}") from None
        if response.status_code != 200:
            raise OpenWeatherError(f"{path}: HTTP {response.status_code}")
        try:
            return response.json()
        except ValueError:
            raise OpenWeatherError(f"{path}: invalid JSON") from None

    async def current(self, lat: float, lon: float) -> tuple[dict, dict]:
        """(weather, air_pollution) gọi song song."""
        coords = {"lat": f"{lat:.5f}", "lon": f"{lon:.5f}"}
        return await asyncio.gather(
            self._get("weather", {**coords, "units": "metric", "lang": "vi"}),
            self._get("air_pollution", coords),
        )
