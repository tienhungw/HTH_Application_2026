import asyncio
import logging

from fastapi import APIRouter, Request
from fastapi.responses import JSONResponse

from app.graph import graph_store

log = logging.getLogger(__name__)
router = APIRouter(tags=["Hệ thống"])


def _db_ok(pool) -> bool:
    try:
        with pool.connection(timeout=2) as conn:
            conn.execute("SELECT 1")
        return True
    except Exception as exc:  # noqa: BLE001
        log.warning("Health: database unavailable: %s", type(exc).__name__)
        return False


@router.get("/health", summary="Tình trạng service",
            description="UP khi đồ thị đã nạp và kết nối được PostgreSQL, Redis; ngược lại DOWN (HTTP 503).")
async def health(request: Request):
    state = request.app.state
    checks = {"graph": graph_store.is_loaded(), "database": False, "redis": False}
    pool = getattr(state, "pool", None)
    if pool is not None:
        checks["database"] = await asyncio.to_thread(_db_ok, pool)
    redis = getattr(state, "redis", None)
    if redis is not None:
        try:
            checks["redis"] = bool(await asyncio.wait_for(redis.ping(), timeout=2))
        except Exception as exc:  # noqa: BLE001
            log.warning("Health: redis unavailable: %s", type(exc).__name__)
    if all(checks.values()):
        return {"status": "UP"}
    return JSONResponse(status_code=503, content={"status": "DOWN", "checks": checks})
