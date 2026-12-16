"""API admin của bộ xếp hạng tuyến: xem bản đang chạy, chạy job (qua bước kiểm tra ngưỡng), rollback, lịch sử."""
import asyncio
import math

from fastapi import APIRouter, Depends, Query, Request

from app.core.errors import AppException, ErrorCode
from app.core.i18n import t
from app.core.security import CurrentUser, admin_user
from app.jobs.scheduler import MANUAL, RankerJobService
from app.repositories import ranking_repository
from app.schemas.admin import (RankerJobPage, RankerJobResponse, RankerJobStartedResponse, RankerStatusResponse,
                               RankerVersionPage, RankerVersionResponse, RouteStatisticsResponse)
from app.schemas.common import ApiResponse, iso_utc, success
from app.schemas.responses import dump

router = APIRouter(prefix="/api/v1/admin/routes", tags=["Admin xếp hạng tuyến"])


def _jobs(request: Request) -> RankerJobService:
    return request.app.state.ranker_jobs


def _version(row) -> RankerVersionResponse:
    return RankerVersionResponse(version=row[0], status=row[1], source=row[2], ranker=row[3], alpha=row[4],
                                 n_trees=row[5], metrics=row[6] or {}, trained_on=row[7] or {},
                                 previous_version=row[8], created_at=iso_utc(row[9]), activated_at=iso_utc(row[10]))


def _job(row) -> RankerJobResponse:
    return RankerJobResponse(id=row[0], trigger=row[1], status=row[2], active_version=row[3], model_version=row[4],
                             checks=row[5] or {}, metrics=row[6] or {}, message=row[7], started_at=iso_utc(row[8]),
                             finished_at=iso_utc(row[9]))


def _page(total: int, page: int, size: int) -> dict:
    pages = math.ceil(total / size) if total else 0
    return {"page": page, "size": size, "total_elements": total, "total_pages": pages, "has_next": page + 1 < pages}


async def _status(request: Request) -> RankerStatusResponse:
    state = request.app.state
    cfg = state.settings.ranker

    def load():
        with state.pool.connection() as conn:
            with conn.cursor() as cur:
                return (ranking_repository.active_version(cur), ranking_repository.valid_feedback_count(cur),
                        ranking_repository.latest_job(cur))

    active, feedback, latest = await asyncio.to_thread(load)
    loaded = state.ranker_registry.active()
    return RankerStatusResponse(
        active=None if active is None else _version(active),
        loaded_version=None if loaded is None else loaded.version,
        thresholds={"schedule_cron": cfg.schedule_cron, "min_new_feedback": cfg.min_new_feedback,
                    "min_new_users": cfg.min_new_users, "min_days_since_last": cfg.min_days_since_last,
                    "max_ndcg3_drop": cfg.max_ndcg3_drop, "holdout_fraction": cfg.holdout_fraction},
        valid_feedback=feedback,
        latest_job=None if latest is None else _job(latest),
        rollback_to=None if active is None else active[8])


@router.get("/ranker", response_model=ApiResponse[RankerStatusResponse], summary="Bộ xếp hạng đang triển khai",
            description="Phiên bản ACTIVE (gói core_B của nhóm hoặc bản huấn luyện lại), chỉ số đánh giá, dữ liệu huấn "
                        "luyện, ngưỡng của job, số lượt phản hồi hợp lệ hiện có, job gần nhất, phiên bản sẽ quay về nếu "
                        "rollback.")
async def ranker(request: Request, _: CurrentUser = Depends(admin_user)):
    return success(dump(await _status(request)), t("route.admin.ranker.success"))


@router.get("/ranker/versions", response_model=ApiResponse[RankerVersionPage], summary="Lịch sử phiên bản",
            description="Mới nhất trước: ACTIVE, RETIRED (đã thay hoặc đã rollback), REJECTED (kém hơn bản đang chạy).")
async def versions(request: Request, page: int = Query(0, ge=0), size: int = Query(20, ge=1, le=100),
                   _: CurrentUser = Depends(admin_user)):
    pool = request.app.state.pool

    def load():
        with pool.connection() as conn:
            with conn.cursor() as cur:
                return ranking_repository.versions(cur, page, size)

    total, rows = await asyncio.to_thread(load)
    body = RankerVersionPage(items=[_version(r) for r in rows], **_page(total, page, size))
    return success(dump(body), t("route.admin.versions.success"))


@router.post("/ranker/jobs", response_model=ApiResponse[RankerJobStartedResponse], status_code=202,
             summary="Chạy job ngay (vẫn kiểm tra ngưỡng)",
             description="Như job 02:00: chưa đủ ngưỡng (lượt hợp lệ mới, số người, số ngày) thì SKIPPED; đủ thì huấn "
                         "luyện lại core_B và chỉ thay khi NDCG@3 không kém bản đang chạy quá ngưỡng. Chạy nền, trả "
                         "jobId ngay (HTTP 202); theo dõi ở /ranker/jobs. Đang có job khác: 8009.")
async def run_job(request: Request, _: CurrentUser = Depends(admin_user)):
    job_id = await _jobs(request).trigger(MANUAL)
    return success(dump(RankerJobStartedResponse(job_id=job_id)), t("route.admin.job.started"), status_code=202)


@router.get("/ranker/jobs", response_model=ApiResponse[RankerJobPage], summary="Lịch sử job",
            description="Mới nhất trước, kèm kết quả kiểm tra ngưỡng (checks) và NDCG@3 của bản mới / bản đang chạy.")
async def jobs(request: Request, page: int = Query(0, ge=0), size: int = Query(20, ge=1, le=100),
               _: CurrentUser = Depends(admin_user)):
    pool = request.app.state.pool

    def load():
        with pool.connection() as conn:
            with conn.cursor() as cur:
                return ranking_repository.jobs(cur, page, size)

    total, rows = await asyncio.to_thread(load)
    body = RankerJobPage(items=[_job(r) for r in rows], **_page(total, page, size))
    return success(dump(body), t("route.admin.jobs.success"))


@router.post("/ranker/rollback", response_model=ApiResponse[RankerStatusResponse],
             summary="Quay về phiên bản trước",
             description="Bản đang chạy → RETIRED, bản trước nó (previousVersion) → ACTIVE, nạp lại ngay. Bản đang chạy "
                         "là gói gốc của nhóm (không có bản trước): 8011.")
async def rollback(request: Request, _: CurrentUser = Depends(admin_user)):
    if await asyncio.to_thread(_jobs(request).rollback) is None:
        raise AppException(ErrorCode.NO_PREVIOUS_MODEL)
    return success(dump(await _status(request)), t("route.admin.rollback.success"))


@router.get("/statistics", response_model=ApiResponse[RouteStatisticsResponse], summary="Thống kê gợi ý tuyến",
            description="Trong `days` ngày gần nhất (1–365): số lần gợi ý theo kiểu tuyến, thời gian trả lời trung bình "
                        "và p95, tỉ lệ có tuyến được chọn, tỉ lệ chọn tuyến hạng 1, điểm đánh giá trung bình, phân bố tag.")
async def statistics(request: Request, days: int = Query(30, ge=1, le=365, description="1–365"),
                     _: CurrentUser = Depends(admin_user)):
    pool = request.app.state.pool

    def load():
        with pool.connection() as conn:
            with conn.cursor() as cur:
                return ranking_repository.statistics(cur, days)

    body = RouteStatisticsResponse(**await asyncio.to_thread(load))
    return success(dump(body), t("route.admin.statistics.success"))
