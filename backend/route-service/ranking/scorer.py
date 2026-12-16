"""
ranking/scorer.py — HÀM XẾP HẠNG DÙNG KHI TRIỂN KHAI (backend gọi file này).

Đọc ranking/deploy/deployment.json (do step10 tạo) và xếp hạng các route ứng viên của MỘT yêu cầu.
Ba khả năng, tùy kết quả đánh giá (protocol 03c.3e, C07–C08):
    ranker = "fuzzy"    điểm = S của Fuzzy v1
    ranker = "core_B"   điểm = alpha · S + hiệu chỉnh XGBoost trên 11 đặc trưng Core
    ranker = "full_B"   điểm = alpha · S + hiệu chỉnh XGBoost trên 22 đặc trưng Full (có đặc trưng người dùng)

Cách dùng
    from ranking.scorer import RouteRanker
    ranker = RouteRanker.load()                    # nạp một lần khi khởi động dịch vụ
    ranked = ranker.rank(candidates_df)            # DataFrame: mỗi dòng một route ứng viên của cùng một yêu cầu

Cột đầu vào bắt buộc: ranker.required_columns (tên giống dataset huấn luyện; xem README trong ranking/deploy/).
    - 8 đặc trưng route của Fuzzy + 3 sở thích (luôn cần, vì mọi phương án đều dùng S)
    - full_B cần thêm 11 cột (4 đặc trưng route + 7 đặc trưng người dùng / ngữ cảnh)
    - sở thích hoặc thể lực không khai báo → None/NaN (KHÔNG điền False)
Kết quả: bản sao của đầu vào + cột fuzzy_S, score, rank (1 = tốt nhất), sắp theo rank.
"""
from __future__ import annotations

import hashlib
import json
from pathlib import Path

import numpy as np
import pandas as pd

ROOT = Path(__file__).resolve().parents[1]
DEPLOY_DIR = ROOT / "ranking/deploy"


def _sha(p: Path) -> str:
    return hashlib.sha256(p.read_bytes()).hexdigest()


class RouteRanker:
    def __init__(self, manifest: dict, engine, spec: dict | None, model):
        self.manifest, self.engine, self.spec, self.model = manifest, engine, spec, model
        self.ranker = manifest["ranker"]
        self.alpha = manifest.get("alpha")
        self.n_trees = manifest.get("n_trees")
        self.feature_set = manifest.get("feature_set")
        self.required_columns = list(manifest["required_columns"])

    @classmethod
    def load(cls, deploy_dir: str | Path = DEPLOY_DIR, verify: bool = True) -> "RouteRanker":
        from fuzzy.engine import FuzzyEngine
        from ranking import preprocess as P

        deploy_dir = Path(deploy_dir)
        man = json.loads((deploy_dir / "deployment.json").read_text(encoding="utf-8"))
        if verify:
            for name, f in man["files"].items():
                if _sha(ROOT / f["path"]) != f["sha256"]:
                    raise RuntimeError(f"{name} ({f['path']}) khác mã băm trong deployment.json")
        engine = FuzzyEngine.from_files(ROOT / man["files"]["fuzzy_mf"]["path"], ROOT / man["files"]["fuzzy_rules"]["path"])
        spec = model = None
        if man["ranker"] != "fuzzy":
            import xgboost as xgb
            spec = P.load_spec(ROOT / man["files"]["preprocess"]["path"])
            model = xgb.XGBRanker()
            model.load_model(str(ROOT / man["files"]["model"]["path"]))
        return cls(man, engine, spec, model)

    def score(self, df: pd.DataFrame) -> pd.DataFrame:
        """Trả về DataFrame (cùng index): fuzzy_S, score."""
        missing = [c for c in self.required_columns if c not in df.columns]
        if missing:
            raise KeyError(f"thiếu cột đầu vào: {missing}")
        s = self.engine.score(df)["S"].to_numpy(dtype=float)
        if self.ranker == "fuzzy":
            return pd.DataFrame({"fuzzy_S": s, "score": s}, index=df.index)
        from ranking import preprocess as P
        X = P.encode(df, self.spec, self.feature_set)
        score = self.model.predict(X, base_margin=float(self.alpha) * s)
        return pd.DataFrame({"fuzzy_S": s, "score": np.asarray(score, dtype=float)}, index=df.index)

    def rank(self, df: pd.DataFrame, tiebreak: str = "route_id") -> pd.DataFrame:
        """Xếp hạng các route của MỘT yêu cầu. Hòa điểm phá bằng cột `tiebreak` (tất định)."""
        out = pd.concat([df, self.score(df)], axis=1)
        tb = out[tiebreak].astype(str) if tiebreak in out.columns else pd.Series(range(len(out)), index=out.index).astype(str)
        order = np.lexsort((tb.to_numpy(), -out["score"].to_numpy()))
        out = out.iloc[order].copy()
        out["rank"] = np.arange(1, len(out) + 1)
        return out
