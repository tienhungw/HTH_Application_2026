import uuid

from fastapi import APIRouter, Depends

from app.api.deps import suggestion_service
from app.core.i18n import t
from app.core.security import CurrentUser, current_user
from app.schemas.common import ApiResponse, success
from app.schemas.requests import SuggestionRequest
from app.schemas.responses import SuggestionResponse, dump
from app.services.suggestion_service import SuggestionService

router = APIRouter(prefix="/api/v1/routes/suggestions", tags=["Gợi ý tuyến chạy"])


@router.post("", response_model=ApiResponse[SuggestionResponse],
             summary="Gợi ý tuyến chạy",
             description="Đổi mục tiêu (quãng đường hoặc calo) sang quãng đường, sinh tuyến vòng (A1 + A2 song song) "
                         "hoặc tuyến thẳng (OW1), chấm điểm theo luật có xét thời tiết, trả 5 tuyến tốt nhất dạng "
                         "GeoJSON. Lỗi: 8001 ngoài vùng bản đồ, 8002 không tìm được tuyến, 8003 mục tiêu ngoài "
                         "1–30 km, 8004 thiếu cân nặng (mục tiêu calo), 8008 hệ thống bận.")
async def create(body: SuggestionRequest, user: CurrentUser = Depends(current_user),
                 service: SuggestionService = Depends(suggestion_service)):
    result = await service.suggest(user, body)
    return success(dump(result), t("route.suggestion.success"))


@router.get("/{requestId}", response_model=ApiResponse[SuggestionResponse],
            summary="Xem lại một lần gợi ý",
            description="Trả lại đúng kết quả của lần gợi ý (5 tuyến đã hiển thị). Chỉ người tạo xem được; "
                        "người khác nhận 8005.")
async def get(requestId: uuid.UUID, user: CurrentUser = Depends(current_user),  # noqa: N803 - tên trong URL
              service: SuggestionService = Depends(suggestion_service)):
    result = await service.get_suggestion(user, requestId)
    return success(dump(result), t("route.suggestion.found"))
