"""
ranking/stage_b.py — HUẤN LUYỆN GIAI ĐOẠN B (học từ phản hồi khảo sát), dùng chung cho step08, step09, step10.

Phương pháp (protocol 03c.3e, C07 — cố định trước, KHÔNG dò trên dữ liệu khảo sát)
    Bắt đầu từ mô hình A đã khóa, huấn luyện tiếp bằng nhãn người thật (gain = số sao − 1):
    thêm 50 cây, learning_rate 0,05, max_depth 3, min_child_weight 5.
    Các cây của mô hình A được giữ nguyên → mô hình B = tri thức Fuzzy (A) + phần hiệu chỉnh học từ người thật.

    Cây nông và learning rate nhỏ vì dữ liệu phản hồi chỉ khoảng 1.500–2.000 dòng: mỗi cây chỉ được phép
    sửa một ít, tránh "quên" những gì đã học ở giai đoạn A và tránh khớp quá mức với vài người tham gia.
"""
from __future__ import annotations

from pathlib import Path

import numpy as np
import pandas as pd

STAGE_B_PARAMS = {
    "objective": "rank:ndcg", "eval_metric": "ndcg@3",
    "lambdarank_pair_method": "topk", "lambdarank_num_pair_per_sample": 10,
    "learning_rate": 0.05, "max_depth": 3, "min_child_weight": 5,
    "subsample": 0.8, "colsample_bytree": 0.8, "reg_lambda": 1.0,
    "tree_method": "hist", "random_state": 20261116, "n_jobs": -1,
}
N_TREES_PRIMARY = 50
N_TREES_SENSITIVITY = (25, 100)          # chỉ để báo cáo độ nhạy (khám phá)


def qid_of(groups: pd.Series) -> np.ndarray:
    codes, _ = pd.factorize(groups, sort=False)
    return codes.astype(np.int64)


def train_stage_b(xgb, model_a_path: str | Path, X: pd.DataFrame, gain: np.ndarray, sessions: pd.Series,
                  n_trees: int = N_TREES_PRIMARY, learning_rate: float | None = None):
    """Trả về XGBRanker = mô hình A + n_trees cây học từ (X, gain). Dữ liệu phải đã sắp theo lượt (session).
    `learning_rate` chỉ dùng cho mô phỏng (step08b); đánh giá thật dùng giá trị trong STAGE_B_PARAMS."""
    q = qid_of(sessions)
    if np.any(np.diff(q) < 0):
        raise ValueError("dữ liệu chưa sắp liền nhau theo lượt.")
    params = dict(STAGE_B_PARAMS)
    if learning_rate is not None:
        params["learning_rate"] = float(learning_rate)
    m = xgb.XGBRanker(**params, n_estimators=int(n_trees))
    m.fit(X, np.asarray(gain, dtype=int), qid=q, xgb_model=str(model_a_path), verbose=False)
    return m


# ---------------------------------------------------------------------------
# Thiết kế LAI: điểm = alpha · S_Fuzzy + phần hiệu chỉnh do XGBoost học từ phản hồi
# ---------------------------------------------------------------------------
# Lý do (mô phỏng step08b): nối tiếp mô hình A khiến B xuất phát thấp hơn Fuzzy ~0,015 NDCG@3 (A chỉ xấp xỉ Fuzzy)
# và càng học càng khớp vào nhiễu. Ở thiết kế lai, B xuất phát ĐÚNG BẰNG Fuzzy (base_margin = alpha · S) và các cây
# chỉ học phần "người thật khác Fuzzy ở đâu". alpha = độ tin vào Fuzzy: alpha lớn → hiệu chỉnh khó đảo thứ hạng Fuzzy.
HYBRID_ALPHA = 10            # chọn bằng mô phỏng step08c (an toàn ở K1, thu hồi cao nhất ở K2/K4) — Changelog C08
HYBRID_N_TREES = 50
HYBRID_SENSITIVITY = [(5, 50), (20, 50), (10, 25), (10, 100)]     # (alpha, số cây) — chỉ báo cáo độ nhạy
HYBRID_PARAMS = {
    "objective": "rank:ndcg", "eval_metric": "ndcg@3",
    "lambdarank_pair_method": "topk", "lambdarank_num_pair_per_sample": 10,
    "learning_rate": 0.05, "max_depth": 3, "min_child_weight": 5,
    "subsample": 0.8, "colsample_bytree": 0.8, "reg_lambda": 1.0,
    "tree_method": "hist", "random_state": 20261116, "n_jobs": -1,
}


def train_hybrid(xgb, X: pd.DataFrame, gain: np.ndarray, sessions: pd.Series, fuzzy_s: np.ndarray,
                 alpha: float, n_trees: int):
    """XGBRanker học phần hiệu chỉnh trên nền alpha · S. Dữ liệu phải đã sắp liền nhau theo lượt."""
    q = qid_of(sessions)
    if np.any(np.diff(q) < 0):
        raise ValueError("dữ liệu chưa sắp liền nhau theo lượt.")
    m = xgb.XGBRanker(**HYBRID_PARAMS, n_estimators=int(n_trees))
    m.fit(X, np.asarray(gain, dtype=int), qid=q, base_margin=float(alpha) * np.asarray(fuzzy_s, dtype=float),
          verbose=False)
    return m


def predict_hybrid(model, X: pd.DataFrame, fuzzy_s: np.ndarray, alpha: float, n_trees: int | None = None) -> np.ndarray:
    """Điểm lai = alpha · S + tổng các cây hiệu chỉnh (n_trees cây đầu nếu chỉ định)."""
    bm = float(alpha) * np.asarray(fuzzy_s, dtype=float)
    if n_trees is None:
        return model.predict(X, base_margin=bm)
    return model.predict(X, base_margin=bm, iteration_range=(0, int(n_trees)))


def load_model(xgb, path: str | Path):
    m = xgb.XGBRanker()
    m.load_model(str(path))
    return m
