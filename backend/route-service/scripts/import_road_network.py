"""Nạp dữ liệu bản đồ của nhóm vào road_network (chạy một lần trong container route-data-init).

1. Áp dụng migrations/ (V0 tạo schema road_network, V1 tạo route_app).
2. road_network.nodes đã có dữ liệu thì bỏ qua, thoát 0.
3. Một transaction: nạp các sheet Excel theo thứ tự khóa ngoại bằng COPY theo lô vào bảng tạm (cột TEXT),
   rồi INSERT ... SELECT đổi kiểu (WKT -> ST_GeomFromText(..., 4326), "[1, 2]" -> BIGINT[], JSON -> JSONB);
   sau đó nạp CSV thời tiết bằng logic của environment_pipeline/import_to_db_v2.py.
4. So số dòng từng bảng với Excel/CSV; lệch thì rollback và thoát 1.

Chạy: python scripts/import_road_network.py --xlsx road_network_export.xlsx --csv hanoi_environment_cleaned_v2.csv
Kết nối: biến DATABASE_URL (postgresql://user:pass@host:5432/route_db).
"""
import argparse
import csv
import datetime as dt
import io
import os
import sys
import time
from pathlib import Path

import openpyxl
import psycopg2
from psycopg2 import sql

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

from app.core.migrations import apply_pending  # noqa: E402
from environment_pipeline import import_to_db_v2 as env  # noqa: E402

SCHEMA = "road_network"
# Thứ tự theo khóa ngoại
SHEETS = ("nodes", "roads", "edges", "route_requests", "algorithm_runs", "generated_routes", "route_features")
BATCH_ROWS = 5000


def _cell(value):
    if value is None:
        return ""
    if isinstance(value, dt.datetime):
        return value.isoformat()
    if isinstance(value, float):
        return repr(value)
    return value


def _column_types(cur, table):
    cur.execute("""SELECT a.attname, format_type(a.atttypid, a.atttypmod)
                   FROM pg_attribute a
                   WHERE a.attrelid = %s::regclass AND a.attnum > 0 AND NOT a.attisdropped""",
                (f"{SCHEMA}.{table}",))
    return dict(cur.fetchall())


def _convert(column, pg_type):
    """Biểu thức SQL đổi cột TEXT của bảng tạm sang kiểu đích."""
    col = sql.Identifier(column)
    if pg_type.startswith("geometry"):
        return sql.SQL("ST_GeomFromText({}, 4326)").format(col)
    if pg_type == "bigint[]":
        # Excel lưu mảng dạng chuỗi "[1, 2, 3]"
        return sql.SQL("translate({}, '[]', '{{}}')::bigint[]").format(col)
    if pg_type == "text[]":
        # requested_algorithms trong Excel là JSON '["A1", "A2"]'
        return sql.SQL("CASE WHEN {c} IS NULL THEN NULL ELSE ARRAY(SELECT jsonb_array_elements_text({c}::jsonb)) END"
                       ).format(c=col)
    return sql.SQL("{}::" + pg_type).format(col)


def load_sheet(cur, ws, table):
    rows = ws.iter_rows(values_only=True)
    header = [h for h in next(rows)]
    types = _column_types(cur, table)
    unknown = [h for h in header if h not in types]
    if unknown:
        raise RuntimeError(f"Sheet {table} has columns not in {SCHEMA}.{table}: {unknown}")
    stage = sql.Identifier(f"stage_{table}")
    cur.execute(sql.SQL("CREATE TEMP TABLE {} ({}) ON COMMIT DROP").format(
        stage, sql.SQL(", ").join(sql.SQL("{} TEXT").format(sql.Identifier(h)) for h in header)))
    copy_sql = sql.SQL("COPY {} ({}) FROM STDIN WITH (FORMAT CSV, NULL '')").format(
        stage, sql.SQL(", ").join(map(sql.Identifier, header))).as_string(cur)
    count = 0
    buffer = io.StringIO(newline="")
    writer = csv.writer(buffer, lineterminator="\n")
    for row in rows:
        if all(v is None for v in row):
            continue
        writer.writerow([_cell(v) for v in row])
        count += 1
        if count % BATCH_ROWS == 0:
            buffer.seek(0)
            cur.copy_expert(copy_sql, buffer)
            buffer = io.StringIO(newline="")
            writer = csv.writer(buffer, lineterminator="\n")
    if buffer.tell():
        buffer.seek(0)
        cur.copy_expert(copy_sql, buffer)
    cur.execute(sql.SQL("INSERT INTO {} ({}) SELECT {} FROM {}").format(
        sql.Identifier(SCHEMA, table),
        sql.SQL(", ").join(map(sql.Identifier, header)),
        sql.SQL(", ").join(_convert(h, types[h]) for h in header),
        stage))
    return count


def load_environment(cur, csv_path):
    """Theo import_to_db_v2.py: kiểm CSV (load_csv), COPY (copy_stream), đối chiếu từng dòng (verify)."""
    df = env.load_csv(csv_path)
    env.check_schema(cur)
    target = sql.Identifier(env.SCHEMA, env.TABLE)
    names = sql.SQL(", ").join(sql.Identifier(c) for c in env.COLUMNS)
    copy_sql = sql.SQL("COPY {} ({}) FROM STDIN WITH (FORMAT CSV, NULL '')").format(target, names)
    cur.copy_expert(copy_sql.as_string(cur), env.copy_stream(df))
    env.verify(cur, target, df)
    return len(df)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--xlsx", type=Path, required=True)
    parser.add_argument("--csv", type=Path, required=True)
    args = parser.parse_args()
    url = os.environ.get("DATABASE_URL")
    if not url:
        print("DATABASE_URL is required", file=sys.stderr)
        return 1
    for path in (args.xlsx, args.csv):
        if not path.is_file():
            print(f"Missing data file: {path}", file=sys.stderr)
            return 1
    conn = psycopg2.connect(url, connect_timeout=10)
    try:
        applied = apply_pending(conn)
        print(f"[MIGRATION] applied={applied or 'none'}")
        with conn.cursor() as cur:
            cur.execute("SELECT EXISTS (SELECT 1 FROM road_network.nodes)")
            if cur.fetchone()[0]:
                print("[SKIP] road_network.nodes already has data")
                return 0
        began = time.monotonic()
        expected = {}
        try:
            with conn.cursor() as cur:
                # Thời điểm trong Excel không có múi giờ: hiểu là giờ Việt Nam
                cur.execute("SET LOCAL timezone = 'Asia/Ho_Chi_Minh'")
                workbook = openpyxl.load_workbook(args.xlsx, read_only=True)
                missing = [s for s in SHEETS if s not in workbook.sheetnames]
                if missing:
                    raise RuntimeError(f"Workbook is missing sheets: {missing}")
                for table in SHEETS:
                    expected[table] = load_sheet(cur, workbook[table], table)
                    print(f"[LOAD] {table}: {expected[table]:,} rows ({time.monotonic() - began:.1f}s)")
                workbook.close()
                expected[env.TABLE] = load_environment(cur, args.csv)
                mismatched = []
                for table, want in expected.items():
                    cur.execute(sql.SQL("SELECT COUNT(*) FROM {}").format(sql.Identifier(SCHEMA, table)))
                    got = cur.fetchone()[0]
                    print(f"[COUNT] {SCHEMA}.{table}: db={got:,} source={want:,}")
                    if got != want:
                        mismatched.append(table)
                if mismatched:
                    raise RuntimeError(f"Row count mismatch: {mismatched}")
                cur.execute("ANALYZE road_network.nodes; ANALYZE road_network.edges; ANALYZE road_network.roads")
            conn.commit()
        except Exception as exc:
            conn.rollback()
            print(f"[ROLLBACK] {exc}", file=sys.stderr)
            return 1
        print(f"[SUCCESS] road network imported in {time.monotonic() - began:.1f}s")
        return 0
    finally:
        conn.close()


if __name__ == "__main__":
    sys.exit(main())
