"""
Step 03D.2 — Nạp dữ liệu ngữ cảnh OSM từ file PBF vào:
    road_network.osm_context_points
    road_network.osm_context_areas

Nguyên tắc:
    * Chỉ GHI vào 2 bảng trên. Các bảng cũ chỉ được ĐỌC (roads, nodes).
    * Toàn bộ thao tác ghi nằm trong 1 transaction; lỗi ở đâu thì không có gì được ghi.
    * Trước khi ghi: kiểm tra file PBF đúng là snapshot đã dùng để dựng bảng roads.
    * Sau khi ghi: tự kiểm tra lại và so số dòng 7 bảng cũ trước/sau.

Cách chạy (từ thư mục gốc RunningRouteSystem):
    python scripts/step03d2_import_osm_context.py --dry-run
    python scripts/step03d2_import_osm_context.py

Tham số mặc định có thể đổi bằng --pbf, --mapping, --snapshot.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
import sys
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

try:
    import osmium
except ImportError:  # pragma: no cover
    sys.exit("Chưa cài pyosmium. Chạy: pip install osmium")

import psycopg2
from psycopg2.extras import Json, execute_values

from gen_road.config import DBConfig

DEFAULT_PBF = ROOT / "data" / "raw" / "osm" / "MapHaDongosm.pbf"
DEFAULT_MAPPING = ROOT / "config" / "osm_context_mapping_v1.json"
DEFAULT_SNAPSHOT = "bbbike_2026-08-27"
REPORT_DIR = ROOT / "data" / "step03d2"

PROTECTED_TABLES = [
    "roads", "edges", "nodes", "generated_routes",
    "route_features", "route_requests", "algorithm_runs",
]


# ---------------------------------------------------------------------------
# 1. Cấu hình phân loại
# ---------------------------------------------------------------------------
def load_mapping(path: Path) -> tuple[dict, str]:
    """Đọc file mapping và tính mapping_hash ổn định (không phụ thuộc khoảng trắng)."""
    mapping = json.loads(path.read_text(encoding="utf-8"))
    canonical = json.dumps(mapping, sort_keys=True, ensure_ascii=False, separators=(",", ":"))
    return mapping, hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def match_points(tags: dict, rules: list, source: str) -> list[tuple[str, str | None]]:
    """Một đối tượng điểm có thể thuộc nhiều category; mỗi category chỉ lấy 1 lần."""
    out, seen = [], set()
    for r in rules:
        if source not in r["sources"] or r["category"] in seen:
            continue
        if tags.get(r["tag"]) in r["values"]:
            subtype = tags.get(r["subtype_from"]) if r.get("subtype_from") else None
            out.append((r["category"], subtype))
            seen.add(r["category"])
    return out


def match_first(tags: dict, rules: list) -> dict | None:
    """Vùng/đường: chỉ nhận quy tắc đầu tiên khớp để không bị tính hai lần."""
    for r in rules:
        if tags.get(r["tag"]) in r["values"]:
            return r
    return None


# ---------------------------------------------------------------------------
# 2. Đọc PBF
# ---------------------------------------------------------------------------
class HighwayCollector(osmium.SimpleHandler):
    """Lượt đọc 1: lấy highway của mọi way để kiểm tra snapshot."""

    def __init__(self):
        super().__init__()
        self.highway: dict[int, str] = {}

    def way(self, w):
        hw = w.tags.get("highway")
        if hw is not None:
            self.highway[w.id] = hw


class ContextCollector(osmium.SimpleHandler):
    """Lượt đọc 2: lấy điểm, vùng (kể cả multipolygon relation) và sông/kênh."""

    def __init__(self, mapping: dict):
        super().__init__()
        self.point_rules = mapping["points"]
        self.area_rules = mapping["areas"]
        self.line_rules = mapping["lines"]
        self.wkb = osmium.geom.WKBFactory()
        self.points: list[dict] = []
        self.areas: list[dict] = []
        self.errors = Counter()

    @staticmethod
    def _tags(obj) -> dict:
        return {t.k: t.v for t in obj.tags}

    def node(self, n):
        if not n.tags:
            return
        tags = self._tags(n)
        hits = match_points(tags, self.point_rules, "node")
        if not hits or not n.location.valid():
            if hits:
                self.errors["point_node_invalid_location"] += 1
            return
        for category, subtype in hits:
            self.points.append({
                "osm_type": "n", "osm_id": n.id, "category": category, "subtype": subtype,
                "name": tags.get("name"), "tags": tags,
                "lon": n.location.lon, "lat": n.location.lat, "snappable": True,
            })

    def way(self, w):
        if not w.tags:
            return
        tags = self._tags(w)

        # POI vẽ dạng polygon (vd toilets, cửa hàng): lấy tâm xấp xỉ bằng trung bình đỉnh.
        hits = match_points(tags, self.point_rules, "way")
        if hits:
            try:
                coords = [(nd.lon, nd.lat) for nd in w.nodes]
                if len(coords) > 1 and coords[0] == coords[-1]:
                    coords = coords[:-1]
                lon = sum(c[0] for c in coords) / len(coords)
                lat = sum(c[1] for c in coords) / len(coords)
                for category, subtype in hits:
                    self.points.append({
                        "osm_type": "w", "osm_id": w.id, "category": category, "subtype": subtype,
                        "name": tags.get("name"), "tags": tags,
                        "lon": lon, "lat": lat, "snappable": False,
                    })
            except (osmium.InvalidLocationError, ZeroDivisionError):
                self.errors["point_way_invalid_location"] += 1

        # Sông, kênh, suối: lưu dạng đường.
        rule = match_first(tags, self.line_rules)
        if rule is not None:
            try:
                self.areas.append({
                    "osm_type": "w", "osm_id": w.id, "category": rule["category"],
                    "context_class": rule["context_class"], "access": tags.get("access"),
                    "name": tags.get("name"), "tags": tags,
                    "wkb_hex": self.wkb.create_linestring(w),
                    "geom_kind": "line", "min_area_m2": None,
                })
            except Exception:  # vị trí thiếu ở rìa vùng trích xuất
                self.errors["line_build_failed"] += 1

    def area(self, a):
        tags = self._tags(a)
        rule = match_first(tags, self.area_rules)
        if rule is None:
            return
        try:
            wkb_hex = self.wkb.create_multipolygon(a)
        except Exception:  # vòng không khép kín ở rìa vùng trích xuất
            self.errors["area_build_failed"] += 1
            return
        self.areas.append({
            "osm_type": "w" if a.from_way() else "r", "osm_id": a.orig_id(),
            "category": rule["category"], "context_class": rule["context_class"],
            "access": tags.get("access"), "name": tags.get("name"), "tags": tags,
            "wkb_hex": wkb_hex, "geom_kind": "polygon",
            "min_area_m2": float(rule.get("min_area_m2", 0)),
        })


# ---------------------------------------------------------------------------
# 3. Ghép điểm vào node của đồ thị (làm trong Python, không cần chỉ mục trên nodes)
# ---------------------------------------------------------------------------
def haversine_m(lon1, lat1, lon2, lat2) -> float:
    r = 6371008.8
    p1, p2 = math.radians(lat1), math.radians(lat2)
    dp, dl = p2 - p1, math.radians(lon2 - lon1)
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(h))


def snap_points(points: list[dict], graph_nodes: list[tuple], tol_m: float, cell: float) -> Counter:
    grid: dict[tuple[int, int], list] = defaultdict(list)
    for node_id, lat, lon in graph_nodes:
        grid[(int(math.floor(lat / cell)), int(math.floor(lon / cell)))].append((node_id, lat, lon))

    stats = Counter()
    for p in points:
        p["snapped_node_id"], p["snap_distance_m"] = None, None
        if not p["snappable"]:
            stats["not_snappable"] += 1
            continue
        ci, cj = int(math.floor(p["lat"] / cell)), int(math.floor(p["lon"] / cell))
        best = None
        for di in (-1, 0, 1):
            for dj in (-1, 0, 1):
                for node_id, lat, lon in grid.get((ci + di, cj + dj), ()):
                    d = haversine_m(p["lon"], p["lat"], lon, lat)
                    if best is None or d < best[1]:
                        best = (node_id, d)
        if best is None:
            stats["no_node_nearby"] += 1
            continue
        p["snap_distance_m"] = round(best[1], 3)
        if best[1] <= tol_m:
            p["snapped_node_id"] = best[0]
            stats[f"snapped_{p['category']}"] += 1
        else:
            stats[f"not_snapped_{p['category']}"] += 1
    return stats


# ---------------------------------------------------------------------------
# 4. Làm việc với DB
# ---------------------------------------------------------------------------
def table_counts(cur) -> dict:
    out = {}
    for t in PROTECTED_TABLES:
        cur.execute(f"SELECT COUNT(*) FROM road_network.{t}")
        out[t] = cur.fetchone()[0]
    return out


def check_snapshot(cur, pbf_highway: dict) -> dict:
    """Mọi road_id phải có trong PBF và cùng giá trị highway; nếu không thì dừng."""
    cur.execute("SELECT road_id, highway FROM road_network.roads")
    rows = cur.fetchall()
    missing = [rid for rid, _ in rows if rid not in pbf_highway]
    mismatch = [rid for rid, hw in rows if rid in pbf_highway and pbf_highway[rid] != hw]
    result = {"roads_in_db": len(rows), "missing_in_pbf": len(missing), "highway_mismatch": len(mismatch),
              "missing_examples": missing[:10], "mismatch_examples": mismatch[:10]}
    if missing or mismatch:
        raise SystemExit(
            "DỪNG: file PBF không khớp với bảng roads "
            f"(thiếu {len(missing)} way, lệch highway {len(mismatch)} way). "
            "Hãy dùng đúng file PBF đã dùng để dựng DB."
        )
    return result


STAGING_SQL = """
CREATE TEMP TABLE tmp_ctx_areas (
    osm_type CHAR(1), osm_id BIGINT, category TEXT, context_class TEXT,
    access TEXT, name TEXT, tags JSONB, wkb_hex TEXT, geom_kind TEXT, min_area_m2 DOUBLE PRECISION
) ON COMMIT DROP;
"""

AREA_PREP_SQL = """
CREATE TEMP TABLE tmp_ctx_areas_ready ON COMMIT DROP AS
WITH g AS (
    SELECT s.*,
           CASE WHEN geom_kind = 'polygon'
                THEN ST_Multi(ST_CollectionExtract(ST_MakeValid(ST_GeomFromWKB(decode(wkb_hex, 'hex'), 4326)), 3))
                ELSE ST_Multi(ST_CollectionExtract(ST_MakeValid(ST_GeomFromWKB(decode(wkb_hex, 'hex'), 4326)), 2))
           END AS geom
    FROM tmp_ctx_areas s
)
SELECT g.*,
       CASE WHEN geom_kind = 'polygon' THEN ST_Area(ST_Transform(geom, 32648)) END AS area_m2
FROM g;
"""

AREA_INSERT_SQL = """
INSERT INTO road_network.osm_context_areas
    (osm_type, osm_id, category, context_class, access, name, area_m2, tags, geom, source_snapshot, mapping_hash)
SELECT osm_type, osm_id, category, context_class, access, name, area_m2, tags, geom, %(snapshot)s, %(mhash)s
FROM tmp_ctx_areas_ready
WHERE geom IS NOT NULL AND NOT ST_IsEmpty(geom)
  AND (geom_kind = 'line' OR area_m2 >= min_area_m2);
"""

AREA_DROP_STATS_SQL = """
SELECT
    COUNT(*) FILTER (WHERE geom IS NULL OR ST_IsEmpty(geom))                                    AS empty_after_makevalid,
    COUNT(*) FILTER (WHERE geom_kind = 'polygon' AND NOT ST_IsEmpty(geom) AND area_m2 < min_area_m2) AS below_min_area
FROM tmp_ctx_areas_ready;
"""

POINT_INSERT_SQL = """
INSERT INTO road_network.osm_context_points
    (osm_type, osm_id, category, subtype, name, tags, snapped_node_id, snap_distance_m,
     geom, source_snapshot, mapping_hash)
VALUES %s
"""
POINT_TEMPLATE = "(%s, %s, %s, %s, %s, %s, %s, %s, ST_SetSRID(ST_MakePoint(%s, %s), 4326), %s, %s)"

VERIFY_SQL = {
    "points_by_category": """
        SELECT category, COUNT(*), COUNT(snapped_node_id)
        FROM road_network.osm_context_points WHERE source_snapshot = %(s)s
        GROUP BY 1 ORDER BY 2 DESC""",
    "areas_by_category": """
        SELECT context_class, category, COUNT(*), ROUND(COALESCE(SUM(area_m2), 0)::numeric)
        FROM road_network.osm_context_areas WHERE source_snapshot = %(s)s
        GROUP BY 1, 2 ORDER BY 1, 3 DESC""",
    "orphan_snaps": """
        SELECT COUNT(*) FROM road_network.osm_context_points p
        LEFT JOIN road_network.nodes n ON n.node_id = p.snapped_node_id
        WHERE p.source_snapshot = %(s)s AND p.snapped_node_id IS NOT NULL AND n.node_id IS NULL""",
    "invalid_area_geoms": """
        SELECT COUNT(*) FROM road_network.osm_context_areas
        WHERE source_snapshot = %(s)s AND NOT ST_IsValid(geom)""",
}


# ---------------------------------------------------------------------------
# 5. Chương trình chính
# ---------------------------------------------------------------------------
def main() -> None:
    ap = argparse.ArgumentParser(description="Step 03D.2: nạp dữ liệu ngữ cảnh OSM")
    ap.add_argument("--pbf", type=Path, default=DEFAULT_PBF)
    ap.add_argument("--mapping", type=Path, default=DEFAULT_MAPPING)
    ap.add_argument("--snapshot", default=DEFAULT_SNAPSHOT)
    ap.add_argument("--dry-run", action="store_true", help="Đọc và kiểm tra, KHÔNG ghi vào DB")
    ap.add_argument("--replace-snapshot", action="store_true",
                    help="Xóa dữ liệu cũ của cùng snapshot trong 2 bảng ngữ cảnh rồi nạp lại")
    args = ap.parse_args()

    if not args.pbf.exists():
        sys.exit(f"Không tìm thấy file PBF: {args.pbf}")
    mapping, mhash = load_mapping(args.mapping)
    print(f"[1] Mapping: {mapping['mapping_version']}  hash={mhash[:12]}...")

    print("[2] Đọc PBF lượt 1 (highway) để kiểm tra snapshot...")
    hc = HighwayCollector()
    hc.apply_file(str(args.pbf))

    print("[3] Đọc PBF lượt 2 (điểm, vùng, sông/kênh)...")
    cc = ContextCollector(mapping)
    cc.apply_file(str(args.pbf), locations=True, idx="flex_mem")
    print(f"    điểm: {len(cc.points)}   vùng+đường: {len(cc.areas)}   lỗi dựng hình: {dict(cc.errors)}")

    cfg = DBConfig.from_env()
    conn = psycopg2.connect(host=cfg.host, port=cfg.port, dbname=cfg.database,
                            user=cfg.user, password=cfg.password)
    report: dict = {
        "step": "03D.2", "run_at": datetime.now(timezone.utc).isoformat(),
        "pbf": str(args.pbf), "pbf_sha256": hashlib.sha256(args.pbf.read_bytes()).hexdigest(),
        "snapshot": args.snapshot, "mapping_version": mapping["mapping_version"], "mapping_hash": mhash,
        "dry_run": args.dry_run, "build_errors": dict(cc.errors),
    }
    try:
        with conn:
            with conn.cursor() as cur:
                print("[4] Kiểm tra PBF khớp với bảng roads...")
                report["snapshot_check"] = check_snapshot(cur, hc.highway)
                print(f"    OK: {report['snapshot_check']['roads_in_db']} road_id đều khớp.")

                before = table_counts(cur)
                report["protected_counts_before"] = before

                cur.execute("SELECT node_id, latitude, longitude FROM road_network.nodes")
                snap_cfg = mapping["snap"]
                report["snap_stats"] = dict(snap_points(cc.points, cur.fetchall(),
                                                        snap_cfg["tolerance_m"], snap_cfg["search_cell_deg"]))
                print(f"[5] Ghép điểm vào node: {report['snap_stats']}")

                report["points_prepared"] = dict(Counter(p["category"] for p in cc.points))
                report["areas_prepared"] = dict(Counter(a["category"] for a in cc.areas))

                if args.dry_run:
                    print("[DRY-RUN] Không ghi gì vào DB.")
                    conn.rollback()
                else:
                    for t in ("osm_context_points", "osm_context_areas"):
                        cur.execute(f"SELECT COUNT(*) FROM road_network.{t} WHERE source_snapshot = %s",
                                    (args.snapshot,))
                        existing = cur.fetchone()[0]
                        if existing and not args.replace_snapshot:
                            raise SystemExit(f"DỪNG: {t} đã có {existing} dòng của snapshot {args.snapshot}. "
                                             "Dùng --replace-snapshot nếu muốn nạp lại.")
                        if existing:
                            cur.execute(f"DELETE FROM road_network.{t} WHERE source_snapshot = %s",
                                        (args.snapshot,))
                            print(f"    Đã xóa {existing} dòng cũ của snapshot trong {t}.")

                    print("[6] Ghi osm_context_points...")
                    execute_values(cur, POINT_INSERT_SQL, [
                        (p["osm_type"], p["osm_id"], p["category"], p["subtype"], p["name"], Json(p["tags"]),
                         p["snapped_node_id"], p["snap_distance_m"], p["lon"], p["lat"], args.snapshot, mhash)
                        for p in cc.points
                    ], template=POINT_TEMPLATE, page_size=1000)

                    print("[7] Ghi osm_context_areas (sửa hình học, tính diện tích, lọc diện tích tối thiểu)...")
                    cur.execute(STAGING_SQL)
                    execute_values(cur, "INSERT INTO tmp_ctx_areas VALUES %s", [
                        (a["osm_type"], a["osm_id"], a["category"], a["context_class"], a["access"],
                         a["name"], Json(a["tags"]), a["wkb_hex"], a["geom_kind"], a["min_area_m2"])
                        for a in cc.areas
                    ], page_size=500)
                    cur.execute(AREA_PREP_SQL)
                    cur.execute(AREA_DROP_STATS_SQL)
                    empty, below = cur.fetchone()
                    report["areas_dropped"] = {"empty_after_makevalid": empty, "below_min_area": below}
                    cur.execute(AREA_INSERT_SQL, {"snapshot": args.snapshot, "mhash": mhash})

                    print("[8] Tự kiểm tra sau khi ghi...")
                    verify = {}
                    for key, sql in VERIFY_SQL.items():
                        cur.execute(sql, {"s": args.snapshot})
                        verify[key] = [list(r) for r in cur.fetchall()]
                    report["verify"] = verify
                    if verify["orphan_snaps"][0][0] != 0:
                        raise SystemExit("DỪNG: có snapped_node_id không tồn tại trong nodes.")
                    if verify["invalid_area_geoms"][0][0] != 0:
                        raise SystemExit("DỪNG: có hình học không hợp lệ trong osm_context_areas.")

                    after = table_counts(cur)
                    report["protected_counts_after"] = after
                    if after != before:
                        raise SystemExit(f"DỪNG: số dòng bảng cũ bị thay đổi: {before} -> {after}")
                    print("    OK: 7 bảng cũ không đổi; không có node mồ côi; hình học hợp lệ.")
            # Ra khỏi khối `with conn` không lỗi -> COMMIT; có lỗi/SystemExit -> ROLLBACK.
    finally:
        conn.close()

    REPORT_DIR.mkdir(parents=True, exist_ok=True)
    suffix = "dryrun" if args.dry_run else "import"
    out = REPORT_DIR / f"step03d2_{suffix}_report_{args.snapshot}.json"
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2, default=str), encoding="utf-8")
    print(f"[XONG] Báo cáo: {out}")


if __name__ == "__main__":
    main()
