"""User Service: chỉ số cơ thể (cân nặng) qua API nội bộ."""
import logging
import uuid
from decimal import Decimal

import httpx

log = logging.getLogger(__name__)


class UserClient:
    def __init__(self, http: httpx.AsyncClient, base_url: str, internal_token: str, timeout_s: float):
        self.http = http
        self.base_url = base_url.rstrip("/")
        self.internal_token = internal_token
        self.timeout_s = timeout_s

    async def weight_kg(self, user_id: uuid.UUID) -> float | None:
        """Cân nặng (kg); None khi chưa có hồ sơ sức khỏe, chưa nhập cân nặng hoặc User Service lỗi."""
        url = f"{self.base_url}/internal/users/{user_id}/body-metrics"
        try:
            response = await self.http.get(url, headers={"X-Internal-Token": self.internal_token},
                                           timeout=self.timeout_s)
        except httpx.HTTPError as exc:
            log.warning("User Service unavailable for body metrics of %s: %s", user_id, type(exc).__name__)
            return None
        if response.status_code != 200:
            if response.status_code >= 500:
                log.warning("User Service returned %d for body metrics of %s", response.status_code, user_id)
            return None
        try:
            value = (response.json().get("result") or {}).get("weightKg")
            weight = float(Decimal(str(value))) if value is not None else None
        except (ValueError, ArithmeticError, AttributeError):
            return None
        return weight if weight and weight > 0 else None
