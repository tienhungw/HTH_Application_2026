"""Running Service: tốc độ trung bình của người dùng (pace profile)."""
import logging
import uuid

import httpx

log = logging.getLogger(__name__)


class RunningClient:
    def __init__(self, http: httpx.AsyncClient, base_url: str, internal_token: str, timeout_s: float):
        self.http = http
        self.base_url = base_url.rstrip("/")
        self.internal_token = internal_token
        self.timeout_s = timeout_s

    async def average_speed_kmh(self, user_id: uuid.UUID) -> float | None:
        """None khi Running chưa có, lỗi, quá 1 giây hoặc chưa có dữ liệu."""
        url = f"{self.base_url}/internal/runs/users/{user_id}/pace-profile"
        try:
            response = await self.http.get(url, headers={"X-Internal-Token": self.internal_token},
                                           timeout=self.timeout_s)
            if response.status_code != 200:
                return None
            value = (response.json().get("result") or {}).get("averageSpeedKmh")
            return float(value) if value is not None else None
        except (httpx.HTTPError, ValueError, AttributeError, TypeError) as exc:
            log.debug("Pace profile unavailable for %s: %s", user_id, type(exc).__name__)
            return None
