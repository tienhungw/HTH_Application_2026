"""Pool kết nối psycopg 3 và adapter `connection()` cho mã của nhóm (DatabaseManager)."""
from contextlib import contextmanager

from psycopg_pool import ConnectionPool


class PoolDatabase:
    """Giống gen_road.db_manager.DatabaseManager: `with db.connection() as conn` nhưng lấy từ pool.

    Mã của nhóm tự commit/rollback; kết nối trả về pool được rollback nếu còn transaction dở.
    """

    def __init__(self, pool: ConnectionPool):
        self.pool = pool

    @contextmanager
    def connection(self):
        with self.pool.connection() as conn:
            yield conn


class CommittingDatabase(PoolDatabase):
    """Như feature_extraction.feature_db.FeatureDatabaseManager: commit khi thành công, rollback khi lỗi."""

    @contextmanager
    def connection(self):
        with self.pool.connection() as conn:
            try:
                yield conn
                conn.commit()
            except Exception:
                conn.rollback()
                raise


def open_pool(url: str, min_size: int, max_size: int) -> ConnectionPool:
    pool = ConnectionPool(url, min_size=min_size, max_size=max_size, open=False,
                          kwargs={"autocommit": False}, name="route-db")
    pool.open(wait=True, timeout=30)
    return pool
