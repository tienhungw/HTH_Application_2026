"""Response (camelCase); tuyến trả về dạng GeoJSON."""
import uuid
from typing import Any, Literal, Optional

from pydantic import BaseModel, Field

from app.schemas.common import CamelModel


class WeatherSnapshot(CamelModel):
    temperature_c: Optional[float] = Field(None, description="Nhiệt độ (°C)")
    feels_like_c: Optional[float] = Field(None, description="Cảm giác như (°C)")
    humidity_pct: Optional[float] = Field(None, description="Độ ẩm (%)")
    wind_speed_ms: Optional[float] = Field(None, description="Gió (m/s)")
    rain_1h_mm: Optional[float] = Field(None, alias="rain1hMm", description="Mưa 1 giờ qua (mm), không có mưa = 0")
    clouds_pct: Optional[float] = Field(None, description="Mây (%)")
    condition: Optional[str] = Field(None, description="Mã thời tiết chính, ví dụ Rain, Clear")
    description: Optional[str] = Field(None, description="Mô tả tiếng Việt của OpenWeatherMap")
    is_dark: Optional[bool] = Field(None, description="Trời tối (theo giờ mặt trời mọc/lặn)")
    aqi: Optional[int] = Field(None, description="Chất lượng không khí thang 1–5 của OpenWeatherMap")
    pm25: Optional[float] = Field(None, description="Bụi PM2.5 (µg/m³)")
    observed_at: Optional[str] = Field(None, description="Thời điểm quan trắc (UTC)")
    source: Literal["OPENWEATHER", "CACHE", "UNAVAILABLE"] = Field(..., description="Nguồn dữ liệu")


class LatLng(CamelModel):
    lat: float
    lng: float


class ComponentScore(CamelModel):
    score: float = Field(..., description="Điểm thành phần 0–1")
    weight: float = Field(..., description="Trọng số sau khi chuẩn hóa")


class RouteProperties(CamelModel):
    route_id: uuid.UUID
    rank: Optional[int] = Field(None, description="Thứ hạng trong lần gợi ý (1 là tốt nhất)")
    algorithm: str = Field(..., description="A1, A2 (tuyến vòng) hoặc OW1 (tuyến thẳng)")
    distance_m: float
    estimated_duration_sec: Optional[int] = Field(None, description="Quãng đường ÷ tốc độ đã dùng")
    estimated_calories: Optional[int] = Field(None, description="Theo MET, chỉ có khi biết cân nặng")
    score: Optional[float] = Field(None, description="Điểm Fuzzy S 0–1 (trung bình có trọng số của scoreBreakdown)")
    ranking_score: Optional[float] = Field(None, description="Điểm xếp hạng của bộ xếp hạng (core_B: 10 · S + hiệu "
                                                             "chỉnh XGBoost); rank sắp theo điểm này")
    score_breakdown: dict[str, ComponentScore] = Field(default_factory=dict, description="Điểm từng tiêu chí Fuzzy: "
                                                       "distanceMatch, fewIntersections, fewMajorRoads, fewTurns, "
                                                       "dedicatedPaths, greenBlue, roundShape")
    start_point: LatLng
    end_point: LatLng
    highlights: list[str] = Field(default_factory=list, description="Tối đa 3 điểm nổi bật đã dịch")


class LineStringGeometry(BaseModel):
    type: Literal["LineString"] = "LineString"
    coordinates: list[list[float]] = Field(..., description="[kinh độ, vĩ độ]")


class RouteFeature(BaseModel):
    type: Literal["Feature"] = "Feature"
    geometry: LineStringGeometry
    properties: RouteProperties


class RouteFeatureCollection(BaseModel):
    type: Literal["FeatureCollection"] = "FeatureCollection"
    features: list[RouteFeature]


class SuggestionResponse(CamelModel):
    request_id: uuid.UUID
    route_type: str
    goal_type: str
    goal_value: float
    target_distance_m: float
    assumed_speed_kmh: Optional[float] = None
    weather: WeatherSnapshot
    scoring_mode: str
    routes: RouteFeatureCollection


class InternalRouteResponse(CamelModel):
    route_id: uuid.UUID
    request_id: uuid.UUID
    route_type: str
    distance_m: float
    geometry: LineStringGeometry
    start_point: LatLng
    end_point: LatLng


class SelectionResponse(CamelModel):
    run_id: uuid.UUID
    route_id: uuid.UUID
    request_id: uuid.UUID
    selected_at: str


def dump(model: BaseModel) -> Any:
    return model.model_dump(mode="json", by_alias=True)
