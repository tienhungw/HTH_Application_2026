"""Chỉ số thoải mái khi chạy (v28): lần rẽ, khoảng cách giữa các lần rẽ, rẽ vụn, loại đường.

Chỉ dùng cho bước chọn route và đánh giá thực nghiệm; KHÔNG phải feature của Fuzzy/XGBoost.

Nhận diện rẽ bám đúng feature v3 (feature_extraction.geometry_features._route_turn_angles):
  1. Đơn giản hóa polyline (hệ mét) bằng Douglas–Peucker, dung sai 2 m — cài lại bằng Python
     thuần theo thuật toán của GEOS (giữ đỉnh khi khoảng cách tới đoạn > dung sai; chọn đỉnh xa
     nhất đầu tiên), để gen_road không phụ thuộc shapely.
  2. Route khép kín: bỏ đỉnh cuối trùng đỉnh đầu, xét mọi đỉnh theo vòng; route mở: bỏ hai đầu.
  3. Lần rẽ = đỉnh có góc đổi hướng >= 30°.
benchmarks/measure_route_comfort.py so sánh số lần rẽ với hàm v3 trên cùng polyline.

Vị trí lần rẽ = quãng đường dọc polyline đã đơn giản hóa, tính từ đỉnh đầu (điểm xuất phát).
Khoảng cách giữa hai lần rẽ liên tiếp; với route khép kín có thêm khoảng từ lần rẽ cuối,
qua điểm xuất phát, tới lần rẽ đầu (điểm xuất phát chỉ là lần rẽ khi góc thật ở đó >= 30°).
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field
from typing import Iterable, Sequence

SIMPLIFY_TOLERANCE_M = 2.0
TURN_THRESHOLD_DEG = 30.0
SHORT_GAP_M = 50.0
GAP_LEVELS_M = (30.0, 50.0, 70.0)

XY = tuple[float, float]


def _seg_dist(p: XY, a: XY, b: XY) -> float:
    ax, ay = a
    dx, dy = b[0] - ax, b[1] - ay
    den = dx * dx + dy * dy
    if den <= 0:
        return math.hypot(p[0] - ax, p[1] - ay)
    t = max(0.0, min(1.0, ((p[0] - ax) * dx + (p[1] - ay) * dy) / den))
    return math.hypot(p[0] - (ax + t * dx), p[1] - (ay + t * dy))


def douglas_peucker(coords: Sequence[XY], tolerance: float) -> list[XY]:
    """Douglas–Peucker giữ hai đầu, không lặp đệ quy (an toàn với route dài)."""
    n = len(coords)
    if n < 3:
        return list(coords)
    keep = [False] * n
    keep[0] = keep[-1] = True
    stack = [(0, n - 1)]
    while stack:
        i, j = stack.pop()
        if j <= i + 1:
            continue
        best, idx = -1.0, -1
        for k in range(i + 1, j):
            d = _seg_dist(coords[k], coords[i], coords[j])
            if d > best:
                best, idx = d, k
        if best > tolerance:
            keep[idx] = True
            stack.append((i, idx))
            stack.append((idx, j))
    return [c for c, k in zip(coords, keep) if k]


def _angle(prev: XY, cur: XY, nxt: XY) -> float:
    vx, vy = cur[0] - prev[0], cur[1] - prev[1]
    wx, wy = nxt[0] - cur[0], nxt[1] - cur[1]
    nv, nw = math.hypot(vx, vy), math.hypot(wx, wy)
    if nv <= 1e-9 or nw <= 1e-9:
        return 0.0
    c = max(-1.0, min(1.0, (vx * wx + vy * wy) / (nv * nw)))
    return math.degrees(math.acos(c))


@dataclass
class TurnProfile:
    length_m: float                      # chiều dài polyline đã đơn giản hóa
    closed: bool
    angles: list[float]                  # góc tại mọi đỉnh được xét (như v3)
    turn_positions_m: list[float]        # vị trí các lần rẽ
    turn_points: list[XY]                # tọa độ các lần rẽ (hệ mét của input)
    gaps_m: list[float] = field(default_factory=list)

    @property
    def turn_count(self) -> int:
        return len(self.turn_positions_m)


def turn_profile(coords: Sequence[XY], *, tolerance: float = SIMPLIFY_TOLERANCE_M,
                 threshold_deg: float = TURN_THRESHOLD_DEG) -> TurnProfile:
    """coords: polyline route trong hệ mét (UTM hoặc chiếu cục bộ), theo thứ tự đi."""
    pts = [(float(x), float(y)) for x, y, *_ in coords]
    simple = douglas_peucker(pts, tolerance)
    if len(simple) < 3:
        return TurnProfile(0.0, False, [], [], [], [])
    closed = math.hypot(simple[0][0] - simple[-1][0], simple[0][1] - simple[-1][1]) <= 1e-6
    ring = simple[:-1] if closed else simple
    n = len(ring)
    cum = [0.0]
    for a, b in zip(simple, simple[1:]):
        cum.append(cum[-1] + math.hypot(b[0] - a[0], b[1] - a[1]))
    total = cum[-1]
    if n < 3:
        return TurnProfile(total, closed, [], [], [], [])
    if closed:
        idx = range(n)
        angles = [_angle(ring[(i - 1) % n], ring[i], ring[(i + 1) % n]) for i in idx]
    else:
        idx = range(1, n - 1)
        angles = [_angle(ring[i - 1], ring[i], ring[i + 1]) for i in idx]
    positions, points = [], []
    for i, a in zip(idx, angles):
        if a >= threshold_deg:
            positions.append(cum[i])
            points.append(ring[i])
    gaps = [b - a for a, b in zip(positions, positions[1:])]
    if closed and len(positions) >= 2:
        gaps.append(total - positions[-1] + positions[0])
    return TurnProfile(total, closed, angles, positions, points, gaps)


def short_gap_stats(profile: TurnProfile, route_length_m: float,
                    levels: Iterable[float] = GAP_LEVELS_M, short_m: float = SHORT_GAP_M) -> dict:
    """Số cặp rẽ liên tiếp cách nhau < mức, trên mỗi km; cụm rẽ vụn dài nhất."""
    km = route_length_m / 1000.0 if route_length_m > 0 else float("nan")
    gaps = profile.gaps_m
    out = {"turn_count": profile.turn_count,
           "turn_density_per_km": profile.turn_count / km if km else float("nan"),
           "median_turn_gap_m": _median(gaps)}
    for level in levels:
        n = sum(g < level for g in gaps)
        out[f"short_gap_pairs_{int(level)}m"] = n
        out[f"short_gap_pairs_{int(level)}m_per_km"] = n / km if km else float("nan")
    out["max_short_turn_cluster"] = _max_cluster(gaps, short_m, profile.closed)
    return out


def _median(values: Sequence[float]) -> float:
    if not values:
        return float("nan")
    s = sorted(values)
    m = len(s) // 2
    return s[m] if len(s) % 2 else (s[m - 1] + s[m]) / 2


def _max_cluster(gaps: Sequence[float], short_m: float, closed: bool) -> int:
    """Số lần rẽ lớn nhất trong một chuỗi mà mọi khoảng cách liên tiếp < short_m (0 nếu không có)."""
    if not gaps:
        return 0
    flags = [g < short_m for g in gaps]
    if closed and all(flags):
        return len(gaps)                      # cả vòng là một cụm: số lần rẽ = số khoảng
    seq = flags + flags if closed else flags  # vòng: cho phép cụm đi qua điểm xuất phát
    best = run = 0
    for f in seq:
        run = run + 1 if f else 0
        best = max(best, run)
    best = min(best, len(gaps))
    return best + 1 if best else 0


def highway_length_shares(steps: Iterable[tuple[object, float]]) -> dict:
    """steps = [(highway, length_m)] -> {highway: tỷ lệ chiều dài}; highway rỗng -> '(none)'."""
    totals: dict = {}
    for highway, length in steps:
        key = str(highway) if highway not in (None, "") else "(none)"
        totals[key] = totals.get(key, 0.0) + float(length)
    s = sum(totals.values())
    return {k: v / s for k, v in totals.items()} if s > 0 else {}


def minor_road_ratio(shares: dict, minor_highways: Iterable[str]) -> float:
    minor = set(minor_highways)
    return float(sum(v for k, v in shares.items() if k in minor))


# ----------------------------------------------------------------------------------------------
# Phân loại cặp rẽ vụn bằng góc rẽ có dấu (nấc 1, bước 1.4) — dùng chung cho đo và chọn route.
# ----------------------------------------------------------------------------------------------
PAIR_CLASSES = ("lech_ngang_nho", "goc_tach_doi", "lech_ngang_lon", "re_cung_chieu", "zigzag_doi_huong")
OSM_PAIR_CLASSES = ("lech_ngang_nho", "goc_tach_doi")   # do cách OSM vẽ, không tính là rẽ vụn thật
NET_STRAIGHT_DEG = 30.0
SMALL_OFFSET_M = 10.0
SPLIT_CORNER_M = 15.0


def _signed_angle(prev: XY, cur: XY, nxt: XY) -> float:
    vx, vy = cur[0] - prev[0], cur[1] - prev[1]
    wx, wy = nxt[0] - cur[0], nxt[1] - cur[1]
    if math.hypot(vx, vy) <= 1e-9 or math.hypot(wx, wy) <= 1e-9:
        return 0.0
    return math.degrees(math.atan2(vx * wy - vy * wx, vx * wx + vy * wy))


def signed_turns(coords: Sequence[XY], *, tolerance: float = SIMPLIFY_TOLERANCE_M,
                 threshold_deg: float = TURN_THRESHOLD_DEG):
    """([(vị trí m, góc có dấu: trái +, phải -)], chiều dài, khép kín) — cùng cách nhận diện với turn_profile."""
    pts = [(float(x), float(y)) for x, y, *_ in coords]
    simple = douglas_peucker(pts, tolerance)
    if len(simple) < 3:
        return [], 0.0, False
    closed = math.hypot(simple[0][0] - simple[-1][0], simple[0][1] - simple[-1][1]) <= 1e-6
    ring = simple[:-1] if closed else simple
    n = len(ring)
    cum = [0.0]
    for a, b in zip(simple, simple[1:]):
        cum.append(cum[-1] + math.hypot(b[0] - a[0], b[1] - a[1]))
    if n < 3:
        return [], cum[-1], closed
    idx = range(n) if closed else range(1, n - 1)
    turns = []
    for i in idx:
        ang = _signed_angle(ring[(i - 1) % n], ring[i], ring[(i + 1) % n])
        if abs(ang) >= threshold_deg:
            turns.append((cum[i], ang))
    return turns, cum[-1], closed


def classify_pair(gap: float, a1: float, a2: float) -> str:
    if a1 * a2 < 0:                                   # rẽ ngược chiều nhau
        if abs(a1 + a2) < NET_STRAIGHT_DEG:
            offset = gap * math.sin(math.radians(min(abs(a1), abs(a2), 90.0)))
            return "lech_ngang_nho" if offset < SMALL_OFFSET_M else "lech_ngang_lon"
        return "zigzag_doi_huong"
    return "goc_tach_doi" if gap < SPLIT_CORNER_M else "re_cung_chieu"


def short_pairs(coords: Sequence[XY], short_m: float = SHORT_GAP_M):
    """([(gap_m, lớp)] của mọi cặp rẽ liên tiếp cách nhau < short_m, số lần rẽ)."""
    turns, total, closed = signed_turns(coords)
    pairs = [(b[0] - a[0], a[1], b[1]) for a, b in zip(turns, turns[1:])]
    if closed and len(turns) >= 2:
        pairs.append((total - turns[-1][0] + turns[0][0], turns[-1][1], turns[0][1]))
    return [(g, classify_pair(g, a1, a2)) for g, a1, a2 in pairs if g < short_m], len(turns)


def project_local(latlons: Sequence[tuple[float, float]]) -> list[XY]:
    """(lat, lon) -> (x, y) mét quanh điểm đầu (phép chiếu phẳng cục bộ; đủ chính xác trong vài km)."""
    if not latlons:
        return []
    lat0, lon0 = latlons[0]
    k = 111_194.9266
    c = math.cos(math.radians(lat0))
    return [((lon - lon0) * k * c, (lat - lat0) * k) for lat, lon in latlons]


def route_comfort_metrics(xy: Sequence[XY], length_m: float,
                          highway_steps: Iterable[tuple[object, float]] = (),
                          minor_highways: Iterable[str] = ("service",)) -> dict:
    """Chỉ số thoải mái của một route (ghi vào metadata; KHÔNG phải feature của mô hình)."""
    km = length_m / 1000.0 if length_m > 0 else float("nan")
    pairs, n_turns = short_pairs(xy)
    real = sum(1 for _, cls in pairs if cls not in OSM_PAIR_CLASSES)
    shares = highway_length_shares(highway_steps)
    return {
        "turn_count": n_turns,
        "turn_density_per_km": round(n_turns / km, 4) if km else None,
        "short_turn_pairs_per_km": round(len(pairs) / km, 4) if km else None,
        "real_short_turn_pairs_per_km": round(real / km, 4) if km else None,
        "minor_road_ratio": round(minor_road_ratio(shares, minor_highways), 4),
    }
