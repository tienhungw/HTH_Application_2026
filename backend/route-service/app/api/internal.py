import uuid

from fastapi import APIRouter, Depends

from app.api.deps import suggestion_service
from app.core.i18n import t
from app.core.security import internal_token
from app.schemas.common import ApiResponse, success
from app.schemas.requests import SelectionRequest
from app.schemas.responses import InternalRouteResponse, SelectionResponse, dump
from app.services.suggestion_service import SuggestionService

router = APIRouter(prefix="/internal/routes", tags=["Nội bộ"], dependencies=[Depends(internal_token)])


@router.get("/{routeId}", response_model=ApiResponse[InternalRouteResponse],
            summary="Tuyến cho Running Service",
            description="Gọi khi bắt đầu chạy theo tuyến: hình học, điểm đầu, điểm cuối. Cần header X-Internal-Token.")
async def get(routeId: uuid.UUID, service: SuggestionService = Depends(suggestion_service)):  # noqa: N803
    result = await service.get_internal_route(routeId)
    return success(dump(result), t("route.route.found"))


@router.post("/{routeId}/selections", response_model=ApiResponse[SelectionResponse],
             summary="Ghi nhận tuyến được chọn",
             description="Running gọi khi người dùng chạy theo tuyến. Gọi lại cùng runId và cùng tuyến vẫn thành công; "
                         "runId đã gắn tuyến khác trả 8007. Đây là nhãn \"được chọn\" để huấn luyện mô hình xếp hạng.")
async def select(routeId: uuid.UUID, body: SelectionRequest,  # noqa: N803
                 service: SuggestionService = Depends(suggestion_service)):
    result = await service.select_route(routeId, body)
    return success(dump(result), t("route.selection.success"))
