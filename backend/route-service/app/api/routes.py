import uuid

from fastapi import APIRouter, Depends

from app.api.deps import suggestion_service
from app.core.i18n import t
from app.core.security import CurrentUser, current_user
from app.schemas.common import ApiResponse, success
from app.schemas.responses import RouteFeature, dump
from app.services.suggestion_service import SuggestionService

router = APIRouter(prefix="/api/v1/routes", tags=["Tuyến chạy"])


@router.get("/{routeId}", response_model=ApiResponse[RouteFeature],
            summary="Chi tiết một tuyến",
            description="Một Feature GeoJSON (LineString kinh độ trước, vĩ độ sau) kèm khoảng cách, thời gian, "
                        "điểm và điểm nổi bật. Không có thì 8006.")
async def get(routeId: uuid.UUID, _: CurrentUser = Depends(current_user),  # noqa: N803 - tên trong URL
              service: SuggestionService = Depends(suggestion_service)):
    feature = await service.get_route(routeId)
    return success(dump(feature), t("route.route.found"))
