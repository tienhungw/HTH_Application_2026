import uuid

import pytest

from app.core.config import Settings
from app.core.errors import AppException, ErrorCode
from app.core.met import calories_to_distance_km, estimated_calories, met
from app.services.goal_service import GoalService

USER = uuid.uuid4()


@pytest.mark.parametrize("speed, expected", [(5, 6.5), (8, 8.4419), (10, 9.6633), (12, 11.4565), (20, 16.8)])
def test_met_matches_running_service(speed, expected):
    assert met(speed) == pytest.approx(expected, abs=1e-4)


def test_met_table_points_and_bounds():
    assert met(6.437376) == pytest.approx(6.5)
    assert met(17.702784) == pytest.approx(16.8)
    assert met(0.5) == 6.5
    assert met(99) == 16.8


def test_calories_to_distance_example():
    assert calories_to_distance_km(300, 60, 8) == pytest.approx(4.738, abs=1e-3)


def test_estimated_calories_is_inverse():
    km = calories_to_distance_km(450, 70, 10)
    assert estimated_calories(km * 1000, 70, 10) == pytest.approx(450)


class FakeUser:
    def __init__(self, weight):
        self.weight = weight

    async def weight_kg(self, user_id):
        return self.weight


class FakeRunning:
    def __init__(self, speed):
        self.speed = speed

    async def average_speed_kmh(self, user_id):
        return self.speed


def goals(weight=60.0, speed=None):
    return GoalService(FakeUser(weight), FakeRunning(speed), Settings())


async def test_calorie_goal_uses_default_speed_when_running_unavailable():
    goal = await goals(60.0, None).resolve(USER, "CALORIES", 300)
    assert goal.speed_kmh == 8.0
    assert goal.target_distance_m == pytest.approx(4738.2, abs=0.1)


async def test_speed_outside_range_falls_back_to_default():
    assert (await goals(speed=25.0).resolve(USER, "DISTANCE", 5000)).speed_kmh == 8.0
    assert (await goals(speed=4.0).resolve(USER, "DISTANCE", 5000)).speed_kmh == 8.0
    assert (await goals(speed=10.0).resolve(USER, "DISTANCE", 5000)).speed_kmh == 10.0


async def test_calorie_goal_without_weight_requires_body_metrics():
    with pytest.raises(AppException) as exc:
        await goals(weight=None).resolve(USER, "CALORIES", 300)
    assert exc.value.error is ErrorCode.BODY_METRICS_REQUIRED


async def test_distance_goal_does_not_need_weight():
    goal = await goals(weight=None).resolve(USER, "DISTANCE", 5000)
    assert goal.target_distance_m == 5000 and goal.weight_kg is None


async def test_calorie_goal_out_of_range():
    with pytest.raises(AppException) as exc:
        await goals(weight=120.0).resolve(USER, "CALORIES", 60)  # ≈ 0.47 km
    assert exc.value.error is ErrorCode.GOAL_OUT_OF_RANGE
    with pytest.raises(AppException):
        await goals(weight=40.0).resolve(USER, "CALORIES", 3000)  # ≈ 71 km
