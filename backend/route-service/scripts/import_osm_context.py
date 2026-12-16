"""Nạp ngữ cảnh OSM (mảng xanh, mặt nước, điểm sang đường, đèn tín hiệu) cho đặc trưng route_context_v1.

Chạy trong container route-data-init, sau scripts/import_road_network.py. Bọc mỏng quanh script của nhóm
(scripts/step03d2_import_osm_context.py, giữ nguyên): kiểm tra PBF khớp bảng roads, ghép điểm vào node,
ghi road_network.osm_context_points / osm_context_areas trong một transaction.

- Snapshot đã nạp với đúng mapping_hash → bỏ qua, thoát 0 (chạy lại an toàn).
- Đã nạp với mapping khác → dừng (không tự xóa dữ liệu).
- Sau khi nạp: so số dòng từng loại với báo cáo nạp của nhóm (data/step03d2 trong RunningRouteSystem);
  lệch thì thoát 1 vì đặc trưng ngữ cảnh sẽ khác dữ liệu đã huấn luyện mô hình.

Chạy: python scripts/import_osm_context.py --pbf /data/MapHaDongosm.pbf
Kết nối: biến DATABASE_URL (postgresql://user:pass@host:5432/route_db).
"""
import argparse
import hashlib
import os
import sys
from pathlib import Path
from urllib.parse import unquote, urlparse

import psycopg2

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

SNAPSHOT = "bbbike_2026-08-27"
MAPPING = ROOT / "config" / "osm_context_mapping_v1.json"
# Báo cáo nạp của nhóm (step03d2_import_report_bbbike_2026-08-27.json): file PBF và số dòng phải khớp
EXPECTED_PBF_SHA256 = "d00c2e375f91a7ec18a0c0fa99f687021b0f232ffc3c48344af5d887c7d4c78d"
EXPECTED_MAPPING_HASH = "c03c0db85df08f8f5dd815e366e2f3ded0ecc14cf88c45467d8c6572414a7c3a"
EXPECTED_POINTS = {"crossing": (1982, 1955), "traffic_signals": (260, 238), "convenience": (210, 1),
                   "toilets": (18, 0), "drinking_water": (1, 0)}
EXPECTED_AREAS = {("blue", "water"): 196, ("blue", "canal"): 44, ("blue", "river"): 30, ("blue", "stream"): 1,
                  ("green", "grass"): 213, ("green", "grassland"): 121, ("green", "park"): 96,
                  ("green", "forest"): 26, ("green", "recreation_ground"): 15, ("green", "wood"): 6,
                  ("green", "garden"): 5}


def _db_env(url: str) -> None:
    """DATABASE_URL → DB_* mà gen_road.config.DBConfig.from_env (script của nhóm) đọc."""
    u = urlparse(url)
    os.environ.update({"DB_USER": unquote(u.username or ""), "DB_PASSWORD": unquote(u.password or ""),
                       "DB_HOST": u.hostname or "localhost", "DB_PORT": str(u.port or 5432),
                       "DB_NAME": u.path.lstrip("/")})


def _loaded(cur) -> set[str]:
    cur.execute("""SELECT DISTINCT mapping_hash FROM road_network.osm_context_points WHERE source_snapshot = %s
                   UNION SELECT DISTINCT mapping_hash FROM road_network.osm_context_areas WHERE source_snapshot = %s""",
                (SNAPSHOT, SNAPSHOT))
    return {r[0] for r in cur.fetchall()}


def verify_counts(cur) -> list[str]:
    cur.execute("""SELECT category, COUNT(*), COUNT(snapped_node_id) FROM road_network.osm_context_points
                   WHERE source_snapshot = %s GROUP BY 1""", (SNAPSHOT,))
    points = {r[0]: (r[1], r[2]) for r in cur.fetchall()}
    cur.execute("""SELECT context_class, category, COUNT(*) FROM road_network.osm_context_areas
                   WHERE source_snapshot = %s GROUP BY 1, 2""", (SNAPSHOT,))
    areas = {(r[0], r[1]): r[2] for r in cur.fetchall()}
    problems = []
    if points != EXPECTED_POINTS:
        problems.append(f"points {points} != {EXPECTED_POINTS}")
    if areas != EXPECTED_AREAS:
        problems.append(f"areas {areas} != {EXPECTED_AREAS}")
    return problems


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("--pbf", type=Path, required=True)
    args = ap.parse_args()
    url = os.environ["DATABASE_URL"]
    if not args.pbf.exists():
        print(f"Không tìm thấy {args.pbf}: bỏ qua ngữ cảnh OSM. Đặt MapHaDongosm.pbf vào infra/route-data/ rồi chạy lại "
              "route-data-init; thiếu dữ liệu này route-service vẫn chạy nhưng crossings/green-blue = trung lập.")
        return 0
    sha = hashlib.sha256(args.pbf.read_bytes()).hexdigest()
    if sha != EXPECTED_PBF_SHA256:
        print(f"DỪNG: {args.pbf} có sha256 {sha}, khác file nhóm dùng để dựng dữ liệu huấn luyện.")
        return 1
    with psycopg2.connect(url) as conn, conn.cursor() as cur:
        loaded = _loaded(cur)
    if loaded == {EXPECTED_MAPPING_HASH}:
        print(f"Ngữ cảnh OSM {SNAPSHOT} đã nạp: bỏ qua")
        return 0
    if loaded:
        print(f"DỪNG: snapshot {SNAPSHOT} đã nạp với mapping_hash khác {sorted(loaded)}; xóa tay rồi chạy lại.")
        return 1

    _db_env(url)
    sys.argv = ["step03d2_import_osm_context.py", "--pbf", str(args.pbf), "--mapping", str(MAPPING),
                "--snapshot", SNAPSHOT]
    from scripts import step03d2_import_osm_context as team  # noqa: E402 - cần DB_* trước khi import
    team.main()

    with psycopg2.connect(url) as conn, conn.cursor() as cur:
        problems = verify_counts(cur)
    if problems:
        print("DỪNG: số dòng khác báo cáo nạp của nhóm: " + "; ".join(problems))
        return 1
    print("Ngữ cảnh OSM: số dòng khớp báo cáo của nhóm")
    return 0


if __name__ == "__main__":
    sys.exit(main())
