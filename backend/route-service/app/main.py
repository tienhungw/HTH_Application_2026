"""FastAPI app: lifespan mở pool DB, chạy migration, nạp đồ thị, mở Redis, HTTP client và process pool."""
import asyncio
import logging
from contextlib import asynccontextmanager

import httpx
import redis.asyncio as aioredis
from fastapi import FastAPI

from app.api import admin, health, internal, routes, suggestions, weather
from app.clients.openweather_client import OpenWeatherClient
from app.clients.running_client import RunningClient
from app.clients.user_client import UserClient
from app.core.config import Settings, get_settings
from app.core.errors import install_handlers
from app.core.i18n import parse_accept_language, set_lang
from app.core.logging import setup_logging
from app.core.migrations import apply_pending
from app.events.consumer import EventConsumer
from app.jobs.scheduler import JOB_LOCK_KEY, RankerJobService
from app.ml.ranker_registry import RankerRegistry
from app.graph import graph_store
from app.repositories.db import open_pool
from app.services.context_service import ContextFeatureService, check_frozen_versions
from app.services.generation_service import GenerationService
from app.services.goal_service import GoalService
from app.services.suggestion_service import SuggestionService
from app.services.weather_service import WeatherService

log = logging.getLogger(__name__)

DESCRIPTION = """
Gợi ý tuyến chạy bộ quanh vị trí người dùng (khu vực Hà Đông – Thanh Xuân).

* **Tuyến vòng (LOOP)**: thuật toán A1 và A2 của nhóm (v28) chạy song song, mỗi bên tìm một pool ứng viên, rồi chọn
  chung một tập tuyến ít trùng nhau.
* **Tuyến thẳng (ONE_WAY)**: thuật toán OW1, kết thúc ở điểm cách khoảng X km.
* **Xếp hạng core_B** của nhóm: 10 · điểm Fuzzy S + hiệu chỉnh XGBoost (50 cây) học từ khảo sát người thật, trên đặc
  trưng route_features_v3 và ngữ cảnh OSM route_context_v1. Job 02:00 chỉ huấn luyện lại khi đủ phản hồi mới.

Gateway kiểm tra JWT và gắn `X-User-Id`, `X-User-Role`. API `/internal/**` cần `X-Internal-Token`.
Mọi response có dạng `{code, message, result, errors?, timestamp}`; thành công `code = 1000`.
"""


class LanguageMiddleware:
    """Đặt ngôn ngữ theo Accept-Language cho cả request (ASGI thuần để contextvar tới được handler)."""

    def __init__(self, app):
        self.app = app

    async def __call__(self, scope, receive, send):
        if scope["type"] == "http":
            headers = dict(scope.get("headers") or [])
            set_lang(parse_accept_language(headers.get(b"accept-language", b"").decode("latin-1")))
        await self.app(scope, receive, send)


def _startup_db(settings: Settings, registry: RankerRegistry, context: ContextFeatureService):
    check_frozen_versions()
    pool = open_pool(settings.database_url, settings.db_pool_min, settings.db_pool_max)
    with pool.connection() as conn:
        applied = apply_pending(conn)
        if applied:
            log.info("Applied migrations: %s", applied)
        if settings.graph_preload:
            graph_store.set_store(graph_store.GraphStore.load(conn))
        context.load(conn)
        registry.ensure_baseline(conn)
        registry.reload(conn)
    return pool


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    # Chỉ tiến trình chính xếp hạng nên chỉ nó nạp mô hình và lớp ngữ cảnh (hai tiến trình sinh tuyến không cần)
    registry = RankerRegistry(settings.ranker_baseline_dir or None)
    context = ContextFeatureService()
    pool = await asyncio.to_thread(_startup_db, settings, registry, context)
    redis = aioredis.from_url(settings.redis_url, socket_timeout=2, socket_connect_timeout=2)
    http = httpx.AsyncClient()
    generation = GenerationService(settings, settings.database_url)
    if settings.graph_preload:
        await asyncio.to_thread(generation.start)
    weather_service = WeatherService(
        OpenWeatherClient(http, settings.openweather_base_url, settings.openweather_api_key,
                          settings.weather_timeout_s), redis, settings)
    goals = GoalService(
        UserClient(http, settings.user_service_url, settings.internal_api_token, settings.user_timeout_s),
        RunningClient(http, settings.running_service_url, settings.internal_api_token, settings.pace_timeout_s),
        settings)
    ranker_jobs = RankerJobService(settings, pool, redis, registry)
    # Kết nối Kafka ở task nền, tự thử lại: Kafka chưa sẵn sàng không được chặn việc gợi ý tuyến
    consumer = EventConsumer(settings, pool) if settings.kafka_enabled else None
    if consumer is not None:
        await consumer.start()
    if settings.scheduler_enabled:
        try:
            await redis.delete(JOB_LOCK_KEY)   # khóa của job bị ngắt khi service dừng
        except Exception:  # noqa: BLE001
            log.warning("Cannot clear ranker job lock")
        ranker_jobs.start_scheduler()
    app.state.settings = settings
    app.state.pool = pool
    app.state.redis = redis
    app.state.weather_service = weather_service
    app.state.ranker_registry = registry
    app.state.ranker_jobs = ranker_jobs
    app.state.suggestion_service = SuggestionService(settings, pool, generation, goals, weather_service, registry,
                                                     context)
    if not settings.openweather_api_key:
        log.warning("OPENWEATHER_API_KEY is empty: weather source will be UNAVAILABLE")
    log.info("route-service ready")
    try:
        yield
    finally:
        if consumer is not None:
            await consumer.stop()
        ranker_jobs.shutdown()
        generation.shutdown()
        await http.aclose()
        await redis.aclose()
        pool.close()


def create_app(*, with_lifespan: bool = True) -> FastAPI:
    setup_logging()
    app = FastAPI(title="Route Service", version="1.0.0", description=DESCRIPTION, docs_url="/docs",
                  lifespan=lifespan if with_lifespan else None,
                  openapi_tags=[
                      {"name": "Gợi ý tuyến chạy", "description": "Sinh và xếp hạng tuyến theo mục tiêu"},
                      {"name": "Thời tiết", "description": "Thời tiết và chất lượng không khí"},
                      {"name": "Tuyến chạy", "description": "Xem tuyến đã sinh"},
                      {"name": "Nội bộ", "description": "Chỉ dành cho service khác, cần X-Internal-Token"},
                      {"name": "Admin xếp hạng tuyến", "description": "Bộ xếp hạng core_B, job huấn luyện lại, "
                                                                      "rollback, thống kê (chỉ admin)"},
                      {"name": "Hệ thống", "description": "Kiểm tra tình trạng"},
                  ])
    install_handlers(app)
    app.add_middleware(LanguageMiddleware)
    # /suggestions và /weather phải đăng ký trước /{routeId}
    app.include_router(suggestions.router)
    app.include_router(weather.router)
    app.include_router(routes.router)
    app.include_router(internal.router)
    app.include_router(admin.router)
    app.include_router(health.router)
    return app


app = create_app()
