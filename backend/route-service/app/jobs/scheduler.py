"""Job bộ xếp hạng lúc 02:00 giờ Việt Nam hoặc khi admin yêu cầu. Job KHÔNG huấn luyện mỗi đêm: chỉ kiểm tra ngưỡng
(app/ml/retrain.plan), đủ mới huấn luyện lại core_B. Khóa Redis route:ranker-job-lock chống chạy hai lần cùng lúc; job
chạy ở tiến trình riêng (một worker) để không chặn các yêu cầu gợi ý."""
import asyncio
import concurrent.futures as cf
import logging
import multiprocessing as mp
import uuid

from apscheduler.schedulers.asyncio import AsyncIOScheduler
from apscheduler.triggers.cron import CronTrigger

from app.core.errors import AppException, ErrorCode
from app.ml.retrain import PROMOTED, run_job

log = logging.getLogger(__name__)

JOB_LOCK_KEY = "route:ranker-job-lock"
SCHEDULE = "SCHEDULE"
MANUAL = "MANUAL"


class RankerJobService:
    def __init__(self, settings, pool, redis, registry):
        self.settings = settings
        self.pool = pool
        self.redis = redis
        self.registry = registry
        # spawn: tiến trình chính có nhiều thread (pool DB, asyncio); fork lúc đó dễ treo
        self.executor = cf.ProcessPoolExecutor(max_workers=1, mp_context=mp.get_context("spawn"))
        self.scheduler: AsyncIOScheduler | None = None
        self._tasks: set[asyncio.Task] = set()

    def start_scheduler(self) -> None:
        self._mark_interrupted()
        cfg = self.settings.ranker
        self.scheduler = AsyncIOScheduler(timezone=self.settings.timezone)
        self.scheduler.add_job(self._scheduled, CronTrigger.from_crontab(cfg.schedule_cron,
                                                                        timezone=self.settings.timezone),
                               id="ranker-job", max_instances=1, coalesce=True)
        self.scheduler.start()
        log.info("Ranker job scheduled at '%s' %s (>= %d new feedback, >= %d users, >= %d days)", cfg.schedule_cron,
                 self.settings.timezone, cfg.min_new_feedback, cfg.min_new_users, cfg.min_days_since_last)

    def shutdown(self) -> None:
        if self.scheduler:
            self.scheduler.shutdown(wait=False)
        self.executor.shutdown(wait=False, cancel_futures=True)

    async def _scheduled(self) -> None:
        try:
            await self.trigger(SCHEDULE)
        except AppException:
            log.info("Scheduled ranker job skipped: another job is running")

    async def trigger(self, trigger: str) -> uuid.UUID:
        """Ghi ranker_jobs RUNNING và trả id ngay; kiểm tra ngưỡng + huấn luyện chạy nền."""
        job_id = uuid.uuid4()
        acquired = await self.redis.set(JOB_LOCK_KEY, str(job_id), nx=True, ex=self.settings.ranker.job_lock_ttl_s)
        if not acquired:
            raise AppException(ErrorCode.TRAINING_IN_PROGRESS)
        try:
            await asyncio.to_thread(self._insert_job, job_id, trigger)
        except Exception:
            await self.redis.delete(JOB_LOCK_KEY)
            raise
        task = asyncio.create_task(self._run(job_id))
        self._tasks.add(task)
        task.add_done_callback(self._tasks.discard)
        return job_id

    async def _run(self, job_id: uuid.UUID) -> None:
        loop = asyncio.get_running_loop()
        try:
            result = await loop.run_in_executor(self.executor, run_job, self.settings.database_url, str(job_id),
                                                self.settings.model_dump_json())
            if result.get("status") == PROMOTED:
                await asyncio.to_thread(self.reload)
        except Exception as exc:  # noqa: BLE001 - tiến trình job chết: vẫn phải đóng bản ghi
            log.exception("Ranker job %s crashed", job_id)
            await asyncio.to_thread(self._fail, job_id, f"{type(exc).__name__}: {exc}")
        finally:
            try:
                if (await self.redis.get(JOB_LOCK_KEY) or b"").decode() == str(job_id):
                    await self.redis.delete(JOB_LOCK_KEY)
            except Exception:  # noqa: BLE001 - khóa sẽ hết hạn sau job-lock-ttl
                log.warning("Cannot release ranker job lock")

    def reload(self) -> None:
        with self.pool.connection() as conn:
            self.registry.reload(conn)

    def rollback(self) -> str | None:
        """Quay về phiên bản trước của bản đang chạy (previous_version). Trả phiên bản mới đang chạy, None nếu không có
        phiên bản trước. Đổi trạng thái trong một transaction rồi nạp lại."""
        with self.pool.connection() as conn:
            with conn.cursor() as cur:
                cur.execute("""SELECT version, previous_version FROM route_app.ranker_versions
                               WHERE status = 'ACTIVE' FOR UPDATE""")
                row = cur.fetchone()
                if row is None or row[1] is None:
                    conn.rollback()
                    return None
                current, previous = row
                cur.execute("UPDATE route_app.ranker_versions SET status = 'RETIRED' WHERE version = %s", (current,))
                cur.execute("""UPDATE route_app.ranker_versions SET status = 'ACTIVE', activated_at = now()
                               WHERE version = %s""", (previous,))
            conn.commit()
            self.registry.reload(conn)
        log.info("Ranker rolled back from %s to %s", current, previous)
        return previous

    def _insert_job(self, job_id, trigger) -> None:
        with self.pool.connection() as conn:
            conn.execute("""INSERT INTO route_app.ranker_jobs (id, trigger, status, active_version)
                            SELECT %s, %s, 'RUNNING',
                                   (SELECT version FROM route_app.ranker_versions WHERE status = 'ACTIVE')""",
                         (str(job_id), trigger))
            conn.commit()

    def _fail(self, job_id, message: str) -> None:
        with self.pool.connection() as conn:
            conn.execute("""UPDATE route_app.ranker_jobs SET status = 'FAILED', message = %s, finished_at = now()
                            WHERE id = %s AND status = 'RUNNING'""", (message[:1000], str(job_id)))
            conn.commit()

    def _mark_interrupted(self) -> None:
        """Service khởi động lại giữa lúc job chạy: bản ghi RUNNING cũ không bao giờ xong nữa."""
        with self.pool.connection() as conn:
            conn.execute("""UPDATE route_app.ranker_jobs SET status = 'FAILED', finished_at = now(),
                            message = 'Interrupted by service restart' WHERE status = 'RUNNING'""")
            conn.commit()
