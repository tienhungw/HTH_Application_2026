"""Body request (Pydantic v2, camelCase)."""
import uuid
from typing import Literal, Optional

from pydantic import Field, ValidationInfo, field_validator

from app.schemas.common import CamelModel

GOAL_LIMITS = {"DISTANCE": (1000.0, 30000.0), "CALORIES": (50.0, 3000.0)}


class RoutePreferences(CamelModel):
    """Sở thích đưa vào bộ xếp hạng (Fuzzy + XGBoost của nhóm). Không gửi / null = không khai báo (KHÔNG coi là false)."""
    prefer_fewer_turns: Optional[bool] = Field(None, description="Muốn ít khúc rẽ (bật tiêu chí ít rẽ)")
    prefer_low_intersections: Optional[bool] = Field(None, description="Muốn ít giao lộ (tiêu chí giao lộ × 1,5)")
    avoid_busy_roads: Optional[bool] = Field(None, description="Tránh đường đông xe (tiêu chí đường lớn × 1,5)")


class SuggestionRequest(CamelModel):
    latitude: float = Field(..., ge=-90, le=90, description="Vĩ độ điểm xuất phát", examples=[20.9365631])
    longitude: float = Field(..., ge=-180, le=180, description="Kinh độ điểm xuất phát", examples=[105.7014037])
    route_type: Literal["LOOP", "ONE_WAY"] = Field(
        ..., description="LOOP: chạy vòng về điểm xuất phát; ONE_WAY: chạy thẳng tới điểm cách khoảng X km")
    goal_type: Literal["DISTANCE", "CALORIES"] = Field(..., description="Mục tiêu theo quãng đường hay calo")
    goal_value: float = Field(..., description="DISTANCE: mét (1000–30000). CALORIES: kcal (50–3000)",
                              examples=[5000])
    preferences: Optional[RoutePreferences] = Field(None, description="Tùy chọn; thiếu thì xếp hạng như người dùng "
                                                                      "không khai báo sở thích")

    @field_validator("goal_value")
    @classmethod
    def _goal_range(cls, value: float, info: ValidationInfo) -> float:
        goal_type = info.data.get("goal_type")
        if goal_type in GOAL_LIMITS:
            low, high = GOAL_LIMITS[goal_type]
            if not low <= value <= high:
                key = "validation.goal_distance" if goal_type == "DISTANCE" else "validation.goal_calories"
                # errors.py dịch khóa này theo Accept-Language
                raise ValueError(f"i18n:{key}|min={low:g},max={high:g}")
        return value


class SelectionRequest(CamelModel):
    run_id: uuid.UUID = Field(..., description="Id buổi chạy bên Running Service")
    user_id: uuid.UUID = Field(..., description="Người chạy")
