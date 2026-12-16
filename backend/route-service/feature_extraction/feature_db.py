
"""Database adapter with transaction management for feature extraction."""

from contextlib import contextmanager

from gen_road.config import DBConfig
from gen_road.db_manager import DatabaseManager


class FeatureDatabaseManager(DatabaseManager):
    """Commit successful transactions and rollback failed ones."""

    @contextmanager
    def connection(self):
        with super().connection() as conn:
            try:
                yield conn
                conn.commit()
            except Exception:
                conn.rollback()
                raise
