"""Đầu vào và phần giải thích của bộ xếp hạng nhóm (ranking/scorer.RouteRanker).

11 cột bắt buộc (ranking/deploy/README_backend.md), tên giống dataset huấn luyện:
    ix_distance_abs_error_ratio         = |chiều dài − cự ly yêu cầu| / cự ly yêu cầu  (route_features_v3)
    route_<tên>                          = cột <tên> của route_features_v3 hoặc route_context_v1
    user_prefer_fewer_turns, user_prefer_low_intersections, user_avoid_busy_roads
                                         = True / False; không khai báo → None (KHÔNG điền False)
"""
import math

import numpy as np
import pandas as pd

# cột RouteRanker → (nguồn, tên cột ở nguồn)
FEATURE_SOURCES = {
    "ix_distance_abs_error_ratio": ("v3", "distance_error_ratio"),
    "route_intersection_density_per_km": ("v3", "intersection_density_per_km"),
    "route_crossings_per_km": ("context", "crossings_per_km"),
    "route_dedicated_path_ratio": ("v3", "dedicated_path_ratio"),
    "route_circularity": ("v3", "circularity"),
    "route_green_blue_exposure_ratio": ("context", "green_blue_exposure_ratio"),
    "route_major_road_ratio": ("v3", "major_road_ratio"),
    "route_turn_density_per_km": ("v3", "turn_density_per_km"),
}
PREFERENCE_COLUMNS = {
    "user_prefer_fewer_turns": "prefer_fewer_turns",
    "user_prefer_low_intersections": "prefer_low_intersections",
    "user_avoid_busy_roads": "avoid_busy_roads",
}
INPUT_COLUMNS = (*FEATURE_SOURCES, *PREFERENCE_COLUMNS)

# Tiêu chí Fuzzy (config/fuzzy_rules_v1.json) → khóa scoreBreakdown / highlights (app dịch theo khóa)
CRITERION_KEYS = {
    "C01": "distanceMatch",
    "C07": "fewTurns",
    "C08": "fewIntersections",
    "C09": "dedicatedPaths",
    "C10": "roundShape",
    "C17": "greenBlue",
    "C19": "fewMajorRoads",
}


def _num(value):
    if value is None or isinstance(value, bool):
        return None
    try:
        number = float(value)
    except (TypeError, ValueError):
        return None
    return number if math.isfinite(number) else None


def input_row(v3: dict | None, context: dict | None, preferences: dict | None) -> dict:
    """Một dòng đầu vào (dict JSON được: None thay NaN) — cũng là ảnh chụp lưu ở suggested_routes.ranker_input."""
    sources = {"v3": v3 or {}, "context": context or {}}
    row = {col: _num(sources[src].get(name)) for col, (src, name) in FEATURE_SOURCES.items()}
    prefs = preferences or {}
    for col, key in PREFERENCE_COLUMNS.items():
        value = prefs.get(key)
        row[col] = None if value is None else bool(value)
    return row


def frame(rows: list[dict], route_ids: list[str]) -> pd.DataFrame:
    """DataFrame cho RouteRanker: số thiếu → NaN, sở thích thiếu → None (giữ kiểu object)."""
    df = pd.DataFrame([{c: r.get(c) for c in INPUT_COLUMNS} for r in rows], columns=list(INPUT_COLUMNS))
    for col in FEATURE_SOURCES:
        df[col] = pd.to_numeric(df[col], errors="coerce").astype(float)
    for col in PREFERENCE_COLUMNS:
        df[col] = df[col].astype(object).where(df[col].notna(), None)
    df.insert(0, "route_id", [str(r) for r in route_ids])
    return df


def breakdown(fuzzy_row: pd.Series, input_values: dict, rules: dict) -> dict:
    """scoreBreakdown từ một dòng FuzzyEngine.score: điểm tiêu chí s_k và trọng số w_k / Σw.

    Bỏ tiêu chí có trọng số 0 (C07 chỉ tính khi người dùng muốn ít rẽ) và tiêu chí không có dữ liệu
    (vd độ tròn của tuyến thẳng): Fuzzy chấm chúng trung lập 0,5 nhưng nêu ra sẽ gây hiểu nhầm.
    rules: FuzzyEngine.rules của bộ xếp hạng đang chạy (config/fuzzy_rules_v1.json).
    """
    weights = {c: float(fuzzy_row.get(f"w_{c}", 0.0)) for c in CRITERION_KEYS}
    total = sum(weights.values())
    out = {}
    for crit, key in CRITERION_KEYS.items():
        w = weights[crit]
        if w <= 0 or total <= 0:
            continue
        features = rules["criteria"][crit]["features"]
        if all(input_values.get(f) is None for f in features):
            continue
        score = float(fuzzy_row[f"s_{crit}"])
        if not np.isfinite(score):
            continue
        out[key] = {"score": round(score, 4), "weight": round(w / total, 4)}
    return out


def highlight_keys(breakdown_: dict | None, min_score: float, count: int) -> list[str]:
    """Tối đa `count` thành phần điểm cao nhất (>= min_score), hòa thì thành phần trọng số lớn hơn trước."""
    if not breakdown_:
        return []
    order = list(CRITERION_KEYS.values())
    items = [(k, float(v["score"]), float(v.get("weight", 0))) for k, v in breakdown_.items()
             if isinstance(v, dict) and "score" in v and k in order]
    items.sort(key=lambda kv: (-kv[1], -kv[2], order.index(kv[0])))
    return [f"highlight.{k}" for k, score, _ in items[:count] if score >= min_score]
