"""Bộ xếp hạng đang chạy (route_app.ranker_versions.status = ACTIVE).

- BASELINE: gói triển khai của nhóm (ranking/deploy: deployment.json + xgb_core_B_final.json), có trong image.
- RETRAINED: core_B huấn luyện lại bởi job (app/ml/retrain.py), nằm trong volume mô hình.
RouteRanker.load kiểm tra mã băm mọi file trong deployment.json; nạp lỗi thì giữ bản đang dùng.
Chỉ tiến trình chính xếp hạng nên chỉ nó nạp mô hình (hai tiến trình sinh tuyến không cần).
"""
import json
import logging
import threading
from dataclasses import dataclass
from datetime import datetime
from pathlib import Path

import numpy as np
import pandas as pd

from ranking.scorer import ROOT, RouteRanker

log = logging.getLogger(__name__)

BASELINE = "BASELINE"
RETRAINED = "RETRAINED"
DEFAULT_BASELINE_DIR = ROOT / "ranking" / "deploy"


def read_manifest(deploy_dir: Path) -> dict:
    return json.loads((Path(deploy_dir) / "deployment.json").read_text(encoding="utf-8"))


def baseline_version(manifest: dict) -> str:
    """Tên phiên bản cố định của gói nhóm, vd core_B-20261118T193820Z."""
    created = datetime.fromisoformat(manifest["created_at"])
    return f"{manifest['ranker']}-{created.strftime('%Y%m%dT%H%M%SZ')}"


def resolve_dir(source: str, artifact_dir: str) -> Path:
    path = Path(artifact_dir)
    return path if path.is_absolute() else ROOT / path


@dataclass
class ActiveRanker:
    version: str
    source: str
    ranker: RouteRanker
    manifest: dict
    activated_at: datetime | None

    @property
    def scoring_mode(self) -> str:
        return self.ranker.ranker.upper()          # CORE_B (hoặc FUZZY / FULL_B nếu nhóm đổi quyết định)


@dataclass
class Scored:
    scores: np.ndarray        # điểm xếp hạng (core_B: 10 · S + hiệu chỉnh), cao là tốt
    fuzzy: pd.DataFrame       # FuzzyEngine.score: s_Cxx, w_Cxx, S
    scoring_mode: str         # CORE_B, hoặc FUZZY khi XGBoost không chấm được
    version: str


def score(active: ActiveRanker, df: pd.DataFrame) -> Scored:
    """Điểm của mọi tuyến trong MỘT lần gợi ý. XGBoost từ chối đầu vào (vd thiếu đặc trưng ngữ cảnh: bảng mã
    không cho NaN) thì dùng điểm Fuzzy S — Fuzzy coi giá trị thiếu là trung lập — thay vì làm hỏng gợi ý."""
    fuzzy = active.ranker.engine.score(df)
    try:
        scores = active.ranker.score(df)["score"].to_numpy(dtype=float)
        mode = active.scoring_mode
    except (KeyError, ValueError) as exc:
        log.warning("Ranker %s cannot score this request (%s); using Fuzzy S", active.version, exc)
        scores = fuzzy["S"].to_numpy(dtype=float)
        mode = "FUZZY"
    return Scored(scores, fuzzy, mode, active.version)


class RankerRegistry:
    def __init__(self, baseline_dir: str | Path | None = None):
        self.baseline_dir = Path(baseline_dir) if baseline_dir else DEFAULT_BASELINE_DIR
        self._active: ActiveRanker | None = None
        self._lock = threading.Lock()

    def active(self) -> ActiveRanker | None:
        return self._active

    def baseline_manifest(self) -> dict:
        return read_manifest(self.baseline_dir)

    def ensure_baseline(self, conn) -> str:
        """Ghi gói của nhóm vào ranker_versions (lần đầu: ACTIVE nếu chưa có bản nào đang chạy)."""
        manifest = self.baseline_manifest()
        version = baseline_version(manifest)
        try:
            artifact_dir = str(self.baseline_dir.resolve().relative_to(ROOT))
        except ValueError:
            artifact_dir = str(self.baseline_dir.resolve())
        with conn.cursor() as cur:
            cur.execute("SELECT pg_advisory_xact_lock(87088)")
            cur.execute("SELECT 1 FROM route_app.ranker_versions WHERE status = 'ACTIVE'")
            has_active = cur.fetchone() is not None
            cur.execute(
                """INSERT INTO route_app.ranker_versions
                   (version, status, source, ranker, artifact_dir, manifest, metrics, trained_on, activated_at)
                   VALUES (%s, %s, 'BASELINE', %s, %s, %s::jsonb, %s::jsonb, %s::jsonb,
                           CASE WHEN %s THEN NULL ELSE now() END)
                   ON CONFLICT (version) DO NOTHING""",
                (version, "RETIRED" if has_active else "ACTIVE", manifest["ranker"], artifact_dir,
                 json.dumps(manifest, ensure_ascii=False), json.dumps(manifest.get("evaluation") or {}),
                 json.dumps(manifest.get("trained_on") or {}), has_active))
        conn.commit()
        return version

    def reload(self, conn) -> ActiveRanker | None:
        """Nạp bản ACTIVE; lỗi thì giữ bản đang dùng, chưa có bản nào thì nạp gói của nhóm."""
        with conn.cursor() as cur:
            cur.execute("""SELECT version, source, artifact_dir, manifest, activated_at
                           FROM route_app.ranker_versions WHERE status = 'ACTIVE'""")
            row = cur.fetchone()
        conn.commit()
        try:
            if row is None:
                raise LookupError("no ACTIVE ranker version")
            version, source, artifact_dir, manifest, activated_at = row
            ranker = RouteRanker.load(resolve_dir(source, artifact_dir))
            active = ActiveRanker(version, source, ranker, manifest, activated_at)
        except Exception:  # noqa: BLE001 - gói hỏng/thiếu không được làm hỏng gợi ý
            log.exception("Cannot load ranker version %s", row[0] if row else None)
            if self._active is not None:
                return self._active
            manifest = self.baseline_manifest()
            active = ActiveRanker(baseline_version(manifest), BASELINE, RouteRanker.load(self.baseline_dir),
                                  manifest, None)
        with self._lock:
            self._active = active
        log.info("Ranker %s (%s, %s) loaded", active.version, active.source, active.ranker.ranker)
        return active

    def load_baseline_only(self) -> ActiveRanker:
        """Không có database (test API): nạp thẳng gói của nhóm."""
        manifest = self.baseline_manifest()
        active = ActiveRanker(baseline_version(manifest), BASELINE, RouteRanker.load(self.baseline_dir), manifest,
                              None)
        with self._lock:
            self._active = active
        return active
