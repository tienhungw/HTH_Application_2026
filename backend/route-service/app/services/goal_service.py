"""Đổi mục tiêu (quãng đường / calo) sang quãng đường mục tiêu (mét)."""
import asyncio
import logging
import uuid
from dataclasses import dataclass

from app.clients.running_client import RunningClient
from app.clients.user_client import UserClient
from app.core.errors import AppException, ErrorCode
from app.core.met import calories_to_distance_km

log = logging.getLogger(__name__)


@dataclass(frozen=True)
class Goal:
    goal_type: str
    goal_value: float
    target_distance_m: float
    weight_kg: float | None
    speed_kmh: float


class GoalService:
    def __init__(self, user_client: UserClient, running_client: RunningClient, settings):
        self.user_client = user_client
        self.running_client = running_client
        self.settings = settings

    async def speed_kmh(self, user_id: uuid.UUID) -> float:
        s = self.settings
        speed = await self.running_client.average_speed_kmh(user_id)
        if speed is None or not s.min_speed_kmh <= speed <= s.max_speed_kmh:
            return s.default_speed_kmh
        return speed

    async def metrics(self, user_id: uuid.UUID) -> tuple[float | None, float]:
        """(cân nặng, tốc độ) gọi song song User và Running."""
        weight, speed = await asyncio.gather(self.user_client.weight_kg(user_id), self.speed_kmh(user_id))
        return weight, speed

    async def resolve(self, user_id: uuid.UUID, goal_type: str, goal_value: float) -> Goal:
        weight, speed = await self.metrics(user_id)
        return self.build(goal_type, goal_value, weight, speed)

    def build(self, goal_type: str, goal_value: float, weight: float | None, speed: float) -> Goal:
        s = self.settings
        if goal_type == "CALORIES":
            if weight is None:
                raise AppException(ErrorCode.BODY_METRICS_REQUIRED)
            target_m = calories_to_distance_km(goal_value, weight, speed) * 1000.0
        else:
            target_m = float(goal_value)
        if not s.min_goal_distance_m <= target_m <= s.max_goal_distance_m:
            raise AppException(ErrorCode.GOAL_OUT_OF_RANGE)
        return Goal(goal_type, float(goal_value), round(target_m, 1), weight, speed)
