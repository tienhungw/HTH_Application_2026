"""Chạy các file migrations/V<n>__*.sql chưa áp dụng, theo thứ tự, trong một transaction.

Chỉ phụ thuộc DB-API (dùng được với psycopg 3 của service và psycopg2 của script nạp dữ liệu).
"""
import logging
import re
from pathlib import Path

log = logging.getLogger(__name__)

MIGRATIONS_DIR = Path(__file__).resolve().parents[2] / "migrations"
_FILE_PATTERN = re.compile(r"^V(\d+)__.+\.sql$")


def discover(directory: Path = MIGRATIONS_DIR) -> list[tuple[int, Path]]:
    found = []
    for path in directory.iterdir():
        match = _FILE_PATTERN.match(path.name)
        if match:
            found.append((int(match.group(1)), path))
    found.sort()
    versions = [v for v, _ in found]
    if len(versions) != len(set(versions)):
        raise RuntimeError(f"Duplicate migration versions in {directory}")
    return found


def apply_pending(conn, directory: Path = MIGRATIONS_DIR) -> list[int]:
    """Áp dụng migration còn thiếu rồi commit; lỗi thì rollback toàn bộ và ném lại."""
    applied_now = []
    try:
        with conn.cursor() as cur:
            cur.execute("CREATE SCHEMA IF NOT EXISTS route_app")
            cur.execute("""CREATE TABLE IF NOT EXISTS route_app.schema_migrations (
                               version    INT PRIMARY KEY,
                               name       TEXT NOT NULL,
                               applied_at TIMESTAMPTZ NOT NULL DEFAULT now())""")
            # Hai tiến trình khởi động cùng lúc: chỉ một bên chạy migration
            cur.execute("SELECT pg_advisory_xact_lock(87087)")
            cur.execute("SELECT version FROM route_app.schema_migrations")
            done = {row[0] for row in cur.fetchall()}
            for version, path in discover(directory):
                if version in done:
                    continue
                log.info("Applying migration %s", path.name)
                cur.execute(path.read_text(encoding="utf-8"))
                cur.execute("INSERT INTO route_app.schema_migrations (version, name) VALUES (%s, %s)",
                            (version, path.name))
                applied_now.append(version)
        conn.commit()
    except Exception:
        conn.rollback()
        raise
    return applied_now
