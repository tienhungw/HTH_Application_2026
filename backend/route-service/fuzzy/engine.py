"""
Hệ suy luận Fuzzy TSK bậc 0 — Step 03c.5.

Một đường code duy nhất cho mọi nơi tính điểm S (dữ liệu tổng hợp, route khảo sát, kiểm thử):
    1. Hàm thuộc 3 tập, phân hoạch Ruspini, điểm neo từ config/fuzzy_mf_v1.json (03c.4).
    2. Luật một tiền đề: hằng số hệ quả 1 (tập tốt) · 0,5 (tập giữa) · 0 (tập kém) → điểm feature s_f.
    3. Điểm tiêu chí s_k (C08 gộp 2 feature theo trọng số nội bộ).
    4. S = Σ w_k(u)·s_k / Σ w_k(u), trọng số theo bậc và modifier theo sở thích user.
"""
from __future__ import annotations

import json
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
import pandas as pd

# ---------------------------------------------------------------------------
# Cấu hình luật mặc định (ghi ra config/fuzzy_rules_v1.json bởi script 03c.5)
# ---------------------------------------------------------------------------
DEFAULT_RULES = {
    "rules_version": "fuzzy_rules_v1",
    "consequents": {"good": 1.0, "middle": 0.5, "bad": 0.0},
    # feature → chiều: "low_good" (tập thấp là tốt) hoặc "high_good"
    "feature_direction": {
        "ix_distance_abs_error_ratio": "low_good",
        "route_intersection_density_per_km": "low_good",
        "route_crossings_per_km": "low_good",
        "route_dedicated_path_ratio": "high_good",
        "route_circularity": "high_good",
        "route_green_blue_exposure_ratio": "high_good",
        "route_major_road_ratio": "low_good",
        "route_turn_density_per_km": "low_good",
    },
    "criteria": {
        "C01": {"features": {"ix_distance_abs_error_ratio": 1.0}, "weight": 3},
        "C08": {"features": {"route_intersection_density_per_km": 0.7, "route_crossings_per_km": 0.3}, "weight": 2},
        "C09": {"features": {"route_dedicated_path_ratio": 1.0}, "weight": 1},
        "C10": {"features": {"route_circularity": 1.0}, "weight": 1},
        "C17": {"features": {"route_green_blue_exposure_ratio": 1.0}, "weight": 2},
        "C19": {"features": {"route_major_road_ratio": 1.0}, "weight": 2},
        "C07": {"features": {"route_turn_density_per_km": 1.0}, "weight": 2},
    },
    "modifiers": {
        "C07": {"preference": "user_prefer_fewer_turns", "type": "activate"},
        "C08": {"preference": "user_prefer_low_intersections", "type": "multiply", "factor": 1.5},
        "C19": {"preference": "user_avoid_busy_roads", "type": "multiply", "factor": 1.5},
    },
    "missing_policy": {
        "feature_value": "điểm feature = 0,5 (trung lập), giữ nguyên trọng số",
        "user_preference": "như false (modifier không hoạt động)",
    },
}


def memberships(x, a: float, b: float, c: float) -> np.ndarray:
    """(n, 3) = thấp, giữa, cao; phân hoạch Ruspini; NaN giữ NaN."""
    x = np.asarray(x, dtype=float)
    low = np.clip((b - x) / (b - a), 0, 1)
    high = np.clip((x - b) / (c - b), 0, 1)
    out = np.column_stack([low, 1 - low - high, high])
    out[np.isnan(x)] = np.nan
    return out


def to_flag(s: pd.Series) -> pd.Series:
    """'True'/'False'/'' (hoa thường bất kỳ), bool, 1/0 → True / False / NaN (thiếu)."""
    if s.dtype == bool:
        return s.astype(object)
    low = s.astype("string").str.strip().str.lower()
    out = pd.Series(np.nan, index=s.index, dtype=object)
    out[low.isin(["true", "1", "t", "yes"])] = True
    out[low.isin(["false", "0", "f", "no"])] = False
    return out


@dataclass
class FuzzyEngine:
    mf: dict                      # nội dung config/fuzzy_mf_v1.json
    rules: dict = field(default_factory=lambda: DEFAULT_RULES)

    @classmethod
    def from_files(cls, mf_path: Path, rules_path: Path | None = None) -> "FuzzyEngine":
        mf = json.loads(Path(mf_path).read_text(encoding="utf-8"))
        rules = json.loads(Path(rules_path).read_text(encoding="utf-8")) if rules_path else DEFAULT_RULES
        return cls(mf=mf, rules=rules)

    # -- tầng 1–2: điểm từng feature ---------------------------------------
    def feature_score(self, feat: str, values) -> np.ndarray:
        a, b, c = self.mf["features"][feat]["anchors"]
        mu = memberships(values, a, b, c)
        cons = self.rules["consequents"]
        low_c, high_c = ((cons["good"], cons["bad"]) if self.rules["feature_direction"][feat] == "low_good"
                         else (cons["bad"], cons["good"]))
        s = mu[:, 0] * low_c + mu[:, 1] * cons["middle"] + mu[:, 2] * high_c
        return np.where(np.isnan(s), cons["middle"], s)          # thiếu → trung lập

    # -- tầng 3: điểm tiêu chí ----------------------------------------------
    def criterion_scores(self, df: pd.DataFrame) -> pd.DataFrame:
        out = {}
        for crit, spec in self.rules["criteria"].items():
            total = sum(spec["features"].values())
            out[crit] = sum(w * self.feature_score(f, pd.to_numeric(df[f], errors="coerce").to_numpy())
                            for f, w in spec["features"].items()) / total
        return pd.DataFrame(out, index=df.index)

    # -- tầng 4: trọng số và điểm S -----------------------------------------
    def weights(self, df: pd.DataFrame) -> pd.DataFrame:
        w = pd.DataFrame({c: float(s["weight"]) for c, s in self.rules["criteria"].items()}, index=df.index)
        for crit, m in self.rules["modifiers"].items():
            on = to_flag(df[m["preference"]]).eq(True).to_numpy()
            if m["type"] == "activate":
                w[crit] = np.where(on, w[crit], 0.0)
            elif m["type"] == "multiply":
                w[crit] = np.where(on, w[crit] * m["factor"], w[crit])
        return w

    def score(self, df: pd.DataFrame) -> pd.DataFrame:
        s = self.criterion_scores(df)
        w = self.weights(df)
        S = (s * w).sum(axis=1) / w.sum(axis=1)
        out = s.add_prefix("s_").join(w.add_prefix("w_"))
        out["S"] = S
        return out
