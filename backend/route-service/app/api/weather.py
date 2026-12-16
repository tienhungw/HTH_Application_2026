from fastapi import APIRouter, Depends, Query

from app.api.deps import weather_service
from app.core.i18n import t
from app.core.security import CurrentUser, current_user
from app.schemas.common import ApiResponse, success
from app.schemas.responses import WeatherSnapshot, dump
from app.services.weather_service import WeatherService

router = APIRouter(prefix="/api/v1/routes", tags=["Thời tiết"])


@router.get("/weather", response_model=ApiResponse[WeatherSnapshot], summary="Thời tiết tại vị trí",
            description="Nhiệt độ, mưa, gió, chất lượng không khí (AQI 1–5), trời tối hay sáng. Cache 15 phút theo "
                        "ô 0,05°: lần gọi sau trong cùng ô trả source = CACHE. Không có dữ liệu thì "
                        "source = UNAVAILABLE.")
async def current(latitude: float = Query(..., ge=-90, le=90, description="Vĩ độ"),
                  longitude: float = Query(..., ge=-180, le=180, description="Kinh độ"),
                  _: CurrentUser = Depends(current_user),
                  service: WeatherService = Depends(weather_service)):
    snapshot = await service.current(latitude, longitude)
    return success(dump(snapshot), t("route.weather.success"))
