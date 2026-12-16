"""Small PostgreSQL/PostGIS access layer. Schema-specific SQL is injectable."""
from contextlib import contextmanager
from typing import Iterator
from .config import DBConfig

try:
    import psycopg2  # type: ignore
except ImportError:  # pragma: no cover - environments using psycopg v3
    try:
        import psycopg as psycopg2  # type: ignore
    except ImportError:
        psycopg2 = None


class DatabaseManager:
    def __init__(self, config: DBConfig):
        self.config = config

    @contextmanager
    def connection(self) -> Iterator:
        if psycopg2 is None:
            raise RuntimeError("psycopg2 (or psycopg v3 compatibility package) is required for PostgreSQL loading")
        conn = psycopg2.connect(
            user=self.config.user, password=self.config.password,
            host=self.config.host, port=self.config.port, dbname=self.config.database,
        )
        try:
            yield conn
        finally:
            conn.close()
