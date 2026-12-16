"""
ranking/metrics.py — CHỈ SỐ XẾP HẠNG DÙNG CHUNG cho step03/04 (giai đoạn A) và step09 (LOPO).

Định nghĩa GIỐNG HỆT script H4 (scripts/step03c7_h4_survey.py) để mọi kết quả so sánh được với nhau:
    - DCG dùng gain mũ 2^g − 1, chiết khấu 1/log2(vị trí + 1)
    - nhóm có DCG lý tưởng = 0 (mọi route cùng nhãn 0) → NDCG không xác định, bị loại khỏi trung bình
    - hòa điểm phá bằng thứ tự cố định trong nhóm (tất định)
    - Kendall τ-b có hiệu chỉnh hòa
"""
from __future__ import annotations

import numpy as np
import pandas as pd


def dcg(gains: np.ndarray, k: int) -> float:
    g = gains[:k]
    return float(np.sum((2.0 ** g - 1) / np.log2(np.arange(2, len(g) + 2))))


def ndcg(order_gains: np.ndarray, k: int) -> float | None:
    ideal = dcg(np.sort(order_gains)[::-1], k)
    return None if ideal == 0 else dcg(order_gains, k) / ideal


def order_by(scores: np.ndarray, positions: np.ndarray, descending: bool = True) -> np.ndarray:
    key = -scores if descending else scores
    return np.lexsort((positions, key))


def kendall_tau_b(x: np.ndarray, y: np.ndarray) -> float | None:
    n = len(x)
    c = d = tx = ty = 0
    for i in range(n):
        for j in range(i + 1, n):
            dx, dy = np.sign(x[i] - x[j]), np.sign(y[i] - y[j])
            if dx == 0 and dy == 0:
                continue
            if dx == 0:
                tx += 1
            elif dy == 0:
                ty += 1
            elif dx == dy:
                c += 1
            else:
                d += 1
    denom = np.sqrt((c + d + tx) * (c + d + ty))
    return None if denom == 0 else (c - d) / denom


def group_metrics(df: pd.DataFrame, score_col: str, label_col: str, group_col: str) -> pd.DataFrame:
    """Một dòng mỗi nhóm: ndcg@3, ndcg@k (toàn nhóm), top1 (route điểm cao nhất có nhãn cao nhất nhóm), kendall.
    Thứ tự trong nhóm = thứ tự dòng của df (đã sắp xếp tất định trước khi gọi)."""
    rows = []
    for g, sub in df.groupby(group_col, sort=False):
        s = sub[score_col].to_numpy(dtype=float)
        y = sub[label_col].to_numpy(dtype=float)
        o = order_by(s, np.arange(len(sub)), True)
        rows.append({group_col: g, "k": len(sub),
                     "ndcg3": ndcg(y[o], 3), "ndcgk": ndcg(y[o], len(sub)),
                     "top1": float(y[o[0]] == y.max()) if y.max() > y.min() else None,
                     "kendall": kendall_tau_b(s, y)})
    return pd.DataFrame(rows)


def summarize(per_group: pd.DataFrame) -> dict:
    out = {}
    for c in ("ndcg3", "ndcgk", "top1", "kendall"):
        v = pd.to_numeric(per_group[c], errors="coerce").dropna()
        out[c] = float(v.mean()) if len(v) else float("nan")
        out[f"{c}_n"] = int(len(v))
    return out


def random_ndcg(df: pd.DataFrame, label_col: str, group_col: str, k: int = 3,
                n_perm: int = 200, seed: int = 0) -> float:
    """NDCG@k kỳ vọng của thứ tự ngẫu nhiên (mốc sàn); cùng quy tắc loại nhóm như ndcg()."""
    rng = np.random.default_rng(seed)
    vals = []
    for _, sub in df.groupby(group_col, sort=False):
        y = sub[label_col].to_numpy(dtype=float)
        if dcg(np.sort(y)[::-1], k) == 0:
            continue
        vals.append(np.mean([ndcg(y[rng.permutation(len(y))], k) for _ in range(n_perm)]))
    return float(np.mean(vals)) if vals else float("nan")
