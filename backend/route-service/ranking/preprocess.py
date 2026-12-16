"""
ranking/preprocess.py — MÃ HÓA ĐẶC TRƯNG DÙNG CHUNG cho giai đoạn A, giai đoạn B và backend.

Mọi nơi cần đưa dữ liệu vào XGBoost (huấn luyện, đánh giá, khảo sát, API) đều gọi `encode()` với
cùng file cấu hình ranking/config/xgb_preprocess_v1.json → cùng thứ tự cột, cùng bảng mã.

Quy tắc (xem SPEC bên dưới; step02 ghi SPEC ra file JSON và đóng băng):
    - Số: giữ nguyên; NaN chỉ được phép ở cột trong `nullable`.
    - Logic (sở thích): True→1, False→0, thiếu→NaN (feature_list_v1: "giữ NaN cho sở thích không khai báo").
    - Thứ bậc: experience BEGINNER/INTERMEDIATE/ADVANCED → 0/1/2; intensity LOW/MODERATE/HIGH → 0/1/2;
      perceived_fitness_level giữ thang 1–5 (thiếu → NaN).
    - Danh mục không thứ tự: requested_goal → one-hot 5 cột goal_*.
    - Giá trị lạ (ngoài bảng mã) → báo lỗi, KHÔNG âm thầm đổi thành NaN.
"""
from __future__ import annotations

import json
from pathlib import Path

import numpy as np
import pandas as pd

PREPROCESS_VERSION = "xgb_preprocess_v1"

BOOL_FEATURES = ["user_prefer_fewer_turns", "user_prefer_low_intersections", "user_avoid_busy_roads",
                 "user_prefer_low_pollution"]
ORDINAL_MAPS = {
    "user_experience_level": {"BEGINNER": 0, "INTERMEDIATE": 1, "ADVANCED": 2},
    "requested_intensity": {"LOW": 0, "MODERATE": 1, "HIGH": 2},
}
ORDINAL_NUMERIC = {"user_perceived_fitness_level": [1, 2, 3, 4, 5]}
ONE_HOT = {"requested_goal": ["EASY_RUN", "ENDURANCE", "FITNESS", "SPEED", "OTHER"]}
# Cột được phép thiếu (NaN đưa thẳng vào XGBoost): sở thích không khai báo, thể lực không khai báo,
# độ tròn không xác định (route tự cắt).
NULLABLE = set(BOOL_FEATURES) | {"user_perceived_fitness_level", "route_circularity"}
NUMERIC_RANGES = {  # kiểm tra miền hợp lệ (min, max); None = không giới hạn
    "ix_distance_abs_error_ratio": (0, None), "route_intersection_density_per_km": (0, None),
    "route_crossings_per_km": (0, None), "route_turn_density_per_km": (0, None),
    "route_mean_radius_m": (0, None), "route_circularity": (0, 1),
    "route_dedicated_path_ratio": (0, 1), "route_green_blue_exposure_ratio": (0, 1),
    "route_major_road_ratio": (0, 1), "route_green_exposure_ratio": (0, 1),
    "route_blue_exposure_ratio": (0, 1), "route_residential_road_ratio": (0, 1),
    "user_comfortable_pace_sec_per_km": (180, 900), "context_target_distance_km": (0, None),
}
_TRUE = {"true", "1", "t", "yes", "y"}
_FALSE = {"false", "0", "f", "no", "n"}


def encoded_columns(raw_features: list[str]) -> list[str]:
    """Thứ tự cột sau mã hóa: giữ thứ tự feature_list, one-hot nở thành nhiều cột tại vị trí của biến gốc."""
    cols: list[str] = []
    for f in raw_features:
        if f in ONE_HOT:
            cols += [f"{f}__{v}" for v in ONE_HOT[f]]
        else:
            cols.append(f)
    return cols


def build_spec(feature_sets: dict[str, list[str]]) -> dict:
    spec = {
        "preprocess_version": PREPROCESS_VERSION,
        "bool_features": BOOL_FEATURES,
        "ordinal_maps": ORDINAL_MAPS,
        "ordinal_numeric": ORDINAL_NUMERIC,
        "one_hot": ONE_HOT,
        "nullable": sorted(NULLABLE),
        "numeric_ranges": NUMERIC_RANGES,
        "feature_sets": {name: {"raw": feats, "encoded": encoded_columns(feats)}
                         for name, feats in feature_sets.items()},
        "missing_policy": "NaN giữ nguyên cho cột nullable; XGBoost học hướng rẽ mặc định cho giá trị thiếu",
        "unknown_category_policy": "báo lỗi",
    }
    return json.loads(json.dumps(spec))  # chuẩn hóa kiểu (tuple → list) để so khớp với file JSON


def load_spec(path: str | Path) -> dict:
    spec = json.loads(Path(path).read_text(encoding="utf-8"))
    if spec.get("preprocess_version") != PREPROCESS_VERSION:
        raise ValueError(f"{path}: preprocess_version khác {PREPROCESS_VERSION}")
    return spec


def _to_bool(s: pd.Series, name: str) -> pd.Series:
    def conv(v):
        if v is None or (isinstance(v, float) and np.isnan(v)) or v is pd.NA:
            return np.nan
        if isinstance(v, (bool, np.bool_)):
            return float(v)
        t = str(v).strip().lower()
        if t == "" or t == "nan":
            return np.nan
        if t in _TRUE:
            return 1.0
        if t in _FALSE:
            return 0.0
        raise ValueError(f"{name}: giá trị logic không hợp lệ {v!r}")
    return s.map(conv).astype(float)


def _check_unknown(s: pd.Series, allowed, name: str) -> None:
    bad = sorted({str(v) for v in s.dropna().unique()} - {str(a) for a in allowed})
    if bad:
        raise ValueError(f"{name}: giá trị ngoài bảng mã {bad}; cho phép {list(allowed)}")


def encode(df: pd.DataFrame, spec: dict, feature_set: str) -> pd.DataFrame:
    """Trả về DataFrame số (float) đúng thứ tự cột `spec.feature_sets[feature_set].encoded`, cùng index với df."""
    raw = spec["feature_sets"][feature_set]["raw"]
    missing = [c for c in raw if c not in df.columns]
    if missing:
        raise KeyError(f"thiếu cột đầu vào: {missing}")
    nullable = set(spec["nullable"])
    out: dict[str, pd.Series] = {}
    for f in raw:
        s = df[f]
        if f in spec["bool_features"]:
            out[f] = _to_bool(s, f)
        elif f in spec["ordinal_maps"]:
            m = spec["ordinal_maps"][f]
            _check_unknown(s, m.keys(), f)
            out[f] = s.map(lambda v, m=m: m[str(v)] if pd.notna(v) else np.nan).astype(float)
        elif f in spec["ordinal_numeric"]:
            v = pd.to_numeric(s, errors="raise").astype(float)
            if ((v.dropna() % 1) != 0).any():
                raise ValueError(f"{f}: thang thứ bậc phải là số nguyên")
            _check_unknown(v.dropna().astype(int), spec["ordinal_numeric"][f], f)
            out[f] = v
        elif f in spec["one_hot"]:
            cats = spec["one_hot"][f]
            if s.isna().any():
                raise ValueError(f"{f}: không được thiếu")
            _check_unknown(s, cats, f)
            for c in cats:
                out[f"{f}__{c}"] = (s.astype(str) == c).astype(float)
        else:
            v = pd.to_numeric(s, errors="raise").astype(float)
            lo, hi = spec["numeric_ranges"].get(f, (None, None))
            vv = v.dropna()
            if lo is not None and (vv < lo).any() or hi is not None and (vv > hi).any():
                raise ValueError(f"{f}: giá trị ngoài miền [{lo}, {hi}]")
            if not np.isfinite(vv).all():
                raise ValueError(f"{f}: có giá trị vô hạn")
            out[f] = v
    X = pd.DataFrame(out, index=df.index)[spec["feature_sets"][feature_set]["encoded"]]
    bad_null = [c for c in X.columns if X[c].isna().any() and c not in nullable]
    if bad_null:
        raise ValueError(f"cột không được phép thiếu nhưng có NaN: {bad_null}")
    return X
