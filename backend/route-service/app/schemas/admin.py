"""Response của API admin (camelCase)."""
import uuid
from typing import Any, Optional

from pydantic import Field

from app.schemas.common import CamelModel


class RankerVersionResponse(CamelModel):
    version: str
    status: str = Field(..., description="ACTIVE (đang chạy), RETIRED (đã thay / đã rollback), REJECTED (kém hơn)")
    source: str = Field(..., description="BASELINE: gói của nhóm; RETRAINED: job huấn luyện lại")
    ranker: str = Field(..., description="core_B: 10 · Fuzzy S + hiệu chỉnh XGBoost 50 cây")
    alpha: Optional[float] = None
    n_trees: Optional[int] = None
    metrics: dict[str, Any] = Field(default_factory=dict, description="NDCG@3 lúc đánh giá (LOPO của nhóm hoặc tập "
                                                                      "giữ lại của job)")
    trained_on: dict[str, Any] = Field(default_factory=dict, description="Số người / lượt khảo sát và phản hồi thật")
    previous_version: Optional[str] = Field(None, description="Bản đang chạy trước khi bản này được kích hoạt")
    created_at: str
    activated_at: Optional[str] = None


class RankerJobResponse(CamelModel):
    id: uuid.UUID
    trigger: str = Field(..., description="SCHEDULE (02:00) hoặc MANUAL")
    status: str = Field(..., description="RUNNING, SKIPPED (chưa đủ ngưỡng), PROMOTED (đã thay mô hình), "
                                         "REJECTED (giữ bản cũ), FAILED")
    active_version: Optional[str] = Field(None, description="Bản đang chạy lúc job bắt đầu")
    model_version: Optional[str] = Field(None, description="Bản mới huấn luyện (nếu có)")
    checks: dict[str, Any] = Field(default_factory=dict, description="Ngưỡng: new_feedback, new_users, days_since_last (value, min, ok)")
    metrics: dict[str, Any] = Field(default_factory=dict)
    message: Optional[str] = None
    started_at: str
    finished_at: Optional[str] = None


class RankerStatusResponse(CamelModel):
    active: Optional[RankerVersionResponse] = Field(None, description="Bản ACTIVE trong database")
    loaded_version: Optional[str] = Field(None, description="Bản tiến trình đang dùng để xếp hạng")
    thresholds: dict[str, Any] = Field(..., description="Ngưỡng của job huấn luyện lại")
    valid_feedback: int = Field(..., description="Số lượt phản hồi hợp lệ hiện có (chạy được tính, có ảnh chụp)")
    latest_job: Optional[RankerJobResponse] = None
    rollback_to: Optional[str] = Field(None, description="Phiên bản sẽ quay về nếu rollback (null: không có)")


class RankerJobStartedResponse(CamelModel):
    job_id: uuid.UUID


class Page(CamelModel):
    page: int
    size: int
    total_elements: int
    total_pages: int
    has_next: bool


class RankerVersionPage(Page):
    items: list[RankerVersionResponse]


class RankerJobPage(Page):
    items: list[RankerJobResponse]


class RouteStatisticsResponse(CamelModel):
    days: int
    suggestions: int
    suggestions_by_route_type: dict[str, int]
    average_elapsed_ms: Optional[float] = None
    p95_elapsed_ms: Optional[float] = None
    selection_rate: Optional[float] = Field(None, description="Tỉ lệ lần gợi ý có tuyến được chọn")
    selections: int
    rank1_selection_rate: Optional[float] = Field(None, description="Tỉ lệ tuyến được chọn là tuyến hạng 1")
    ratings: int
    average_rating: Optional[float] = None
    tag_distribution: dict[str, int]
