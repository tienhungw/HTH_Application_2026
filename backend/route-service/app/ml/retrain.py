"""Job huấn luyện lại core_B: kiểm tra ngưỡng → (đủ thì) huấn luyện → so với bản đang chạy → thay hoặc giữ.

1. Ngưỡng (đếm từ lần huấn luyện trước; chưa có thì từ khi bản đang chạy được kích hoạt):
   >= min_new_feedback lượt hợp lệ mới, của >= min_new_users người, và >= min_days_since_last ngày. Chưa đủ: SKIPPED.
2. Dữ liệu = dữ liệu khảo sát của nhóm (ranking/data/step07/feedback_dataset.csv, gain = số sao − 1)
   + phản hồi thật từ app (mỗi lượt hợp lệ = một nhóm, đặc trưng lấy từ ảnh chụp lúc xếp hạng).
3. Huấn luyện bằng ranking.stage_b.train_hybrid với tham số đã khóa (alpha = 10, 50 cây, HYBRID_PARAMS).
4. Tập giữ lại theo NGƯỜI: người dùng app có băm user_id < holdout_fraction (cố định qua mọi lần chạy, nên không mô
   hình nào từng học họ). Người khảo sát luôn ở tập huấn luyện vì gói của nhóm đã học họ.
5. Thay mô hình khi NDCG@3 (ranking.metrics, giống step09) của bản mới >= bản đang chạy − max_ndcg3_drop. Không: REJECTED.

Nhãn phản hồi thật (quy ước của route-service, cùng thang gain 0–4 với khảo sát):
   tuyến được chọn: số sao − 1, chạy chưa xong (completion < completed_min_ratio) thì trừ thêm 1 (tối thiểu 0);
   tuyến hiển thị nhưng không được chọn: UNCHOSEN_GAIN = 1 (ứng với 2 sao).
Lượt hợp lệ: run.rated của buổi chạy được tính (counted), tuyến chọn nằm trong các tuyến đã hiển thị của một lần gợi ý
có ảnh chụp đầu vào. Một lần gợi ý có nhiều buổi chạy được chấm: lấy lần chấm mới nhất.

`plan`, `build_real_groups`, `train_and_compare` là hàm thuần (test không cần database); `run_job` chạy trong tiến trình
riêng: đọc database, gọi các hàm trên, lưu file mô hình và ghi ranker_versions / ranker_jobs.
"""
import hashlib
import json
import logging
from dataclasses import dataclass, field
from datetime import datetime, timedelta, timezone
from pathlib import Path

import numpy as np
import pandas as pd

from ranking import metrics as M
from ranking import preprocess as P
from ranking import stage_b as B
from ranking.scorer import ROOT, RouteRanker

from app.ml.ranker_input import FEATURE_SOURCES, INPUT_COLUMNS

log = logging.getLogger(__name__)

SURVEY_DATASET = ROOT / "ranking" / "data" / "step07" / "feedback_dataset.csv"
SURVEY_SHA256 = "fa95c10ea0457eb12f45ccb33db665ca4555078e0f3d9c1eddf83b18075ac946"
LOPO_LOCK = ROOT / "ranking" / "config" / "xgb_lopo_lock.json"
UNCHOSEN_GAIN = 1
# Bảng mã của nhóm chỉ cho thiếu độ tròn (route tự cắt / tuyến thẳng); thiếu cột khác thì bỏ cả lượt
REQUIRED_FEATURES = [c for c in FEATURE_SOURCES if c != "route_circularity"]
GROUP_COLUMNS = ["participant_id", "session_id", "seq", "display_position", "gain"]

SKIPPED, PROMOTED, REJECTED, FAILED = "SKIPPED", "PROMOTED", "REJECTED", "FAILED"


def _sha(path: Path) -> str:
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()


# ---------------------------------------------------------------------------------------------------------------
# 1. Ngưỡng
# ---------------------------------------------------------------------------------------------------------------
@dataclass
class Plan:
    ready: bool
    checks: dict
    cutoff: datetime | None             # rated_at mới nhất sẽ được dùng (mốc của lần sau)


def plan(new_feedback: list[dict], last_training_at: datetime | None, now: datetime, cfg) -> Plan:
    """new_feedback: lượt hợp lệ có rated_at sau mốc lần trước ({user_id, rated_at})."""
    users = {str(f["user_id"]) for f in new_feedback}
    days = None if last_training_at is None else (now - last_training_at) / timedelta(days=1)
    checks = {
        "new_feedback": {"value": len(new_feedback), "min": cfg.min_new_feedback,
                         "ok": len(new_feedback) >= cfg.min_new_feedback},
        "new_users": {"value": len(users), "min": cfg.min_new_users, "ok": len(users) >= cfg.min_new_users},
        "days_since_last": {"value": None if days is None else round(days, 2), "min": cfg.min_days_since_last,
                            "ok": days is None or days >= cfg.min_days_since_last},
    }
    cutoff = max((f["rated_at"] for f in new_feedback), default=None)
    return Plan(all(c["ok"] for c in checks.values()), checks, cutoff)


# ---------------------------------------------------------------------------------------------------------------
# 2. Dữ liệu
# ---------------------------------------------------------------------------------------------------------------
def real_gain(chosen: bool, stars: int | None, completion_ratio: float | None, completed_min_ratio: float) -> int:
    if not chosen:
        return UNCHOSEN_GAIN
    gain = int(stars) - 1
    if completion_ratio is None or float(completion_ratio) < completed_min_ratio:
        gain -= 1
    return max(0, min(4, gain))


def is_holdout(user_id: str, seed: str, fraction: float) -> bool:
    digest = hashlib.sha256(f"{seed}:{user_id}".encode()).digest()
    return int.from_bytes(digest[:8], "big") / 2 ** 64 < fraction


def build_real_groups(feedback: list[dict], shown: dict[str, list[dict]], completed_min_ratio: float) -> pd.DataFrame:
    """feedback: một lượt mỗi lần gợi ý {request_id, user_id, route_id, rating, completion_ratio}.
    shown: request_id → [{route_id, rank, ranker_input}] các tuyến đã hiển thị.
    Trả DataFrame cùng cột với dữ liệu khảo sát (participant_id = "app:<user_id>", session_id = request_id)."""
    rows = []
    seq: dict[str, int] = {}
    for f in sorted(feedback, key=lambda f: (str(f["user_id"]), str(f["request_id"]))):
        routes = sorted(shown.get(str(f["request_id"]), []), key=lambda r: r["rank"])
        if not any(str(r["route_id"]) == str(f["route_id"]) for r in routes):
            continue
        n = seq[str(f["user_id"])] = seq.get(str(f["user_id"]), 0) + 1
        for r in routes:
            chosen = str(r["route_id"]) == str(f["route_id"])
            snapshot = r["ranker_input"] or {}
            rows.append({"participant_id": f"app:{f['user_id']}", "session_id": f"app:{f['request_id']}", "seq": n,
                         "display_position": f"{int(r['rank']):02d}", "route_id": str(r["route_id"]),
                         "gain": real_gain(chosen, f["rating"], f.get("completion_ratio"), completed_min_ratio),
                         **{c: snapshot.get(c) for c in INPUT_COLUMNS}})
    columns = [*GROUP_COLUMNS, "route_id", *INPUT_COLUMNS]
    return pd.DataFrame(rows, columns=columns)


def load_survey(path: Path = SURVEY_DATASET) -> pd.DataFrame:
    if _sha(path) != SURVEY_SHA256:
        raise RuntimeError(f"{path} khác dữ liệu khảo sát của nhóm (sha256)")
    df = pd.read_csv(path, low_memory=False, encoding="utf-8-sig")
    return df[[*GROUP_COLUMNS, "route_id", *INPUT_COLUMNS]].copy()


def _ordered(df: pd.DataFrame) -> pd.DataFrame:
    """Đúng khóa sắp của step10 (participant_id, seq, display_position): thứ tự dòng ảnh hưởng subsample của XGBoost.
    Lượt liền nhau (stage_b đòi hỏi) vì mỗi (người, seq) là một lượt."""
    out = df.copy()
    out["display_position"] = out["display_position"].astype(str)
    out["seq"] = out["seq"].astype(int)
    return out.sort_values(["participant_id", "seq", "display_position"], kind="mergesort").reset_index(drop=True)


# ---------------------------------------------------------------------------------------------------------------
# 3–5. Huấn luyện, đánh giá, quyết định
# ---------------------------------------------------------------------------------------------------------------
@dataclass
class Outcome:
    status: str
    message: str
    model: object = None
    metrics: dict = field(default_factory=dict)
    trained_on: dict = field(default_factory=dict)


def ndcg3(scores: np.ndarray, df: pd.DataFrame) -> tuple[float, int]:
    """NDCG@3 trung bình theo lượt (ranking.metrics: nhóm cùng nhãn bị loại), số lượt tính được."""
    scored = df.assign(_score=np.asarray(scores, dtype=float))
    summary = M.summarize(M.group_metrics(scored, "_score", "gain", "session_id"))
    return summary["ndcg3"], summary["ndcg3_n"]


def complete_sessions(real: pd.DataFrame) -> pd.DataFrame:
    """Bỏ lượt có tuyến thiếu đặc trưng bắt buộc (vd lúc đó chưa nạp ngữ cảnh OSM)."""
    if real.empty:
        return real
    bad = real.loc[real[REQUIRED_FEATURES].isna().any(axis=1), "session_id"].unique()
    return real[~real["session_id"].isin(bad)]


def train_and_compare(survey: pd.DataFrame, real: pd.DataFrame, active: RouteRanker, cfg) -> Outcome:
    import xgboost as xgb
    dropped = int(real.session_id.nunique()) if len(real) else 0
    real = complete_sessions(real)
    dropped -= int(real.session_id.nunique()) if len(real) else 0
    spec = active.spec if active.spec is not None else P.load_spec(ROOT / "ranking/config/xgb_preprocess_v1.json")
    feature_set = active.feature_set or "xgboost_core"
    users = real["participant_id"].str.removeprefix("app:") if len(real) else pd.Series(dtype=str)
    held = users.map(lambda u: is_holdout(u, cfg.holdout_seed, cfg.holdout_fraction)) if len(real) else users
    real_train, real_eval = real[~held.astype(bool)], real[held.astype(bool)]
    train = _ordered(pd.concat([survey, real_train], ignore_index=True))
    evaluation = _ordered(real_eval)
    trained_on = {"survey_participants": int(survey.participant_id.nunique()),
                  "survey_sessions": int(survey.session_id.nunique()),
                  "app_users": int(real_train.participant_id.nunique()),
                  "app_sessions": int(real_train.session_id.nunique()), "rows": int(len(train)),
                  "holdout_users": int(real_eval.participant_id.nunique()),
                  "holdout_sessions": int(real_eval.session_id.nunique()),
                  "app_sessions_dropped_incomplete": dropped,
                  "dataset_sha256": hashlib.sha256(
                      pd.util.hash_pandas_object(train.astype(str), index=False).values.tobytes()).hexdigest()}
    if evaluation.empty:
        return Outcome(REJECTED, "No held-out app feedback to evaluate on; keeping the active model",
                       trained_on=trained_on)
    s_train = active.engine.score(train)["S"].to_numpy(dtype=float)
    X = P.encode(train, spec, feature_set)
    model = B.train_hybrid(xgb, X, train["gain"].to_numpy(), train["session_id"], s_train, B.HYBRID_ALPHA,
                           B.HYBRID_N_TREES)
    s_eval = active.engine.score(evaluation)["S"].to_numpy(dtype=float)
    candidate_scores = B.predict_hybrid(model, P.encode(evaluation, spec, feature_set), s_eval, B.HYBRID_ALPHA)
    cand, n = ndcg3(candidate_scores, evaluation)
    current, _ = ndcg3(active.score(evaluation)["score"].to_numpy(dtype=float), evaluation)
    fuzzy, _ = ndcg3(s_eval, evaluation)
    metrics = {"ndcg3_candidate": cand, "ndcg3_active": current, "ndcg3_fuzzy": fuzzy, "holdout_sessions_scored": n,
               "max_ndcg3_drop": cfg.max_ndcg3_drop, "alpha": B.HYBRID_ALPHA, "n_trees": B.HYBRID_N_TREES}
    if n == 0 or not np.isfinite(cand) or not np.isfinite(current):
        return Outcome(REJECTED, "Held-out sessions carry no ranking information (all labels equal)", model,
                       metrics, trained_on)
    if cand >= current - cfg.max_ndcg3_drop:
        return Outcome(PROMOTED, f"NDCG@3 {cand:.4f} >= active {current:.4f} - {cfg.max_ndcg3_drop}", model, metrics,
                       trained_on)
    return Outcome(REJECTED, f"NDCG@3 {cand:.4f} < active {current:.4f} - {cfg.max_ndcg3_drop}", model, metrics,
                   trained_on)


def check_locked_code() -> None:
    """Như step10 --real: stage_b.py, preprocess.py, metrics.py, fuzzy/engine.py phải đúng bản đã khóa (LOPO)."""
    lock = json.loads(LOPO_LOCK.read_text(encoding="utf-8"))
    for rel_path in ("ranking/stage_b.py", "ranking/preprocess.py", "ranking/metrics.py", "fuzzy/engine.py"):
        if _sha(ROOT / rel_path) != lock["code"][rel_path]:
            raise RuntimeError(f"{rel_path} khác bản đã khóa trong {LOPO_LOCK.name}")
    params = lock["parameters"]
    if (params["alpha"], params["n_trees"], params["hybrid_params"]) != (B.HYBRID_ALPHA, B.HYBRID_N_TREES,
                                                                         B.HYBRID_PARAMS):
        raise RuntimeError("alpha / số cây / tham số XGBoost khác bản đã khóa")


def write_version(models_dir: Path, version: str, model, active: RouteRanker, base_manifest: dict,
                  outcome: Outcome) -> tuple[Path, dict]:
    """Thư mục phiên bản: xgb_core_B.json + deployment.json đúng định dạng step10 (RouteRanker.load đọc được)."""
    import xgboost as xgb
    out = (Path(models_dir) / version).resolve()
    out.mkdir(parents=True, exist_ok=True)
    model.get_booster().set_attr(ranker=active.ranker, feature_set=active.feature_set, alpha=str(B.HYBRID_ALPHA),
                                 n_trees=str(B.HYBRID_N_TREES), stage="B_hybrid_retrained", version=version)
    model_path = out / f"xgb_{active.ranker}.json"
    model.save_model(str(model_path))
    files = {k: v for k, v in base_manifest["files"].items() if k != "model"}
    files["model"] = {"path": str(model_path), "sha256": _sha(model_path)}
    manifest = {**{k: base_manifest[k] for k in ("deployment", "ranker", "feature_set", "required_columns",
                                                 "encoded_columns") if k in base_manifest},
                "demo": False, "version": version, "created_at": datetime.now(timezone.utc).isoformat(),
                "protocol": base_manifest.get("protocol"), "alpha": B.HYBRID_ALPHA, "n_trees": B.HYBRID_N_TREES,
                "hybrid_params": B.HYBRID_PARAMS, "xgboost": xgb.__version__, "stage": "B_hybrid_retrained",
                "trained_on": outcome.trained_on, "evaluation": outcome.metrics, "files": files}
    (out / "deployment.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    RouteRanker.load(out)          # tự kiểm tra: nạp lại được và mã băm khớp
    return out, manifest


def new_version(now: datetime, ranker: str = "core_B") -> str:
    return f"{ranker}-r{now.astimezone(timezone.utc).strftime('%Y%m%dT%H%M%SZ')}"


# ---------------------------------------------------------------------------------------------------------------
# Tiến trình job
# ---------------------------------------------------------------------------------------------------------------
VALID_FEEDBACK_SQL = """
SELECT DISTINCT ON (f.request_id) f.request_id, f.user_id, f.route_id, f.rating, f.completion_ratio, f.rated_at
FROM route_app.route_feedback f
JOIN route_app.suggested_routes sr ON sr.request_id = f.request_id AND sr.route_id = f.route_id
WHERE f.counted AND sr.shown AND sr.ranker_input IS NOT NULL
ORDER BY f.request_id, f.rated_at DESC
"""
SHOWN_SQL = """
SELECT request_id, route_id, rank, ranker_input FROM route_app.suggested_routes
WHERE shown AND ranker_input IS NOT NULL AND request_id = ANY(%s::uuid[])
"""


def _last_training(cur):
    """(thời điểm, mốc rated_at) của lần huấn luyện trước; chưa có thì lúc kích hoạt bản đang chạy."""
    cur.execute("""SELECT finished_at, (checks->>'feedback_cutoff')::timestamptz FROM route_app.ranker_jobs
                   WHERE status IN ('PROMOTED', 'REJECTED') ORDER BY started_at DESC LIMIT 1""")
    row = cur.fetchone()
    if row is not None:
        return row[0], row[1]
    cur.execute("SELECT activated_at, feedback_cutoff FROM route_app.ranker_versions WHERE status = 'ACTIVE'")
    row = cur.fetchone()
    return (row[0], row[1]) if row is not None else (None, None)


def _finish(cur, job_id, status, *, checks=None, metrics=None, message="", model_version=None, active_version=None):
    cur.execute("""UPDATE route_app.ranker_jobs SET status = %s, checks = %s::jsonb, metrics = %s::jsonb,
                       message = %s, model_version = %s, active_version = %s, finished_at = now()
                   WHERE id = %s""",
                (status, json.dumps(checks or {}, default=str), json.dumps(metrics or {}, default=str),
                 message[:1000], model_version, active_version, str(job_id)))


def run_job(database_url: str, job_id: str, settings_json: str) -> dict:
    """Chạy trong tiến trình riêng (ProcessPoolExecutor một worker, spawn): không chặn các yêu cầu gợi ý."""
    import psycopg

    from app.core.config import Settings
    from app.core.logging import setup_logging
    from app.ml.ranker_registry import RankerRegistry, resolve_dir

    setup_logging()
    settings = Settings.model_validate_json(settings_json)
    cfg = settings.ranker
    now = datetime.now(timezone.utc)
    try:
        with psycopg.connect(database_url) as conn:
            with conn.cursor() as cur:
                cur.execute("""SELECT version, source, artifact_dir, manifest FROM route_app.ranker_versions
                               WHERE status = 'ACTIVE'""")
                active_row = cur.fetchone()
                if active_row is None:
                    raise RuntimeError("No ACTIVE ranker version")
                active_version = active_row[0]
                last_at, last_cutoff = _last_training(cur)
                cur.execute(VALID_FEEDBACK_SQL)
                columns = [d.name for d in cur.description]
                feedback = [dict(zip(columns, r)) for r in cur.fetchall()]
                new = [f for f in feedback if last_cutoff is None or f["rated_at"] > last_cutoff]
                p = plan(new, last_at, now, cfg)
                checks = {**p.checks, "feedback_cutoff": p.cutoff, "previous_cutoff": last_cutoff,
                          "valid_feedback_total": len(feedback)}
                if not p.ready:
                    _finish(cur, job_id, SKIPPED, checks=checks, message="Thresholds not met",
                            active_version=active_version)
                    conn.commit()
                    log.info("Ranker job %s skipped: %s", job_id, p.checks)
                    return {"status": SKIPPED, "version": None}
                cur.execute(SHOWN_SQL, ([str(f["request_id"]) for f in feedback],))
                shown: dict[str, list[dict]] = {}
                for request_id, route_id, rank, ranker_input in cur.fetchall():
                    shown.setdefault(str(request_id), []).append(
                        {"route_id": route_id, "rank": rank, "ranker_input": ranker_input})
            conn.commit()

            check_locked_code()
            active = RouteRanker.load(resolve_dir(active_row[1], active_row[2]))
            real = build_real_groups(feedback, shown, cfg.completed_min_ratio)
            outcome = train_and_compare(load_survey(), real, active, cfg)
            version = None
            if outcome.model is not None:
                version = new_version(now, active.ranker)
                base_manifest = RankerRegistry().baseline_manifest()
                out_dir, manifest = write_version(Path(cfg.models_dir), version, outcome.model, active,
                                                  base_manifest, outcome)
            with conn.cursor() as cur:
                if version is not None:
                    promoted = outcome.status == PROMOTED
                    if promoted:
                        cur.execute("UPDATE route_app.ranker_versions SET status = 'RETIRED' WHERE status = 'ACTIVE'")
                    cur.execute(
                        """INSERT INTO route_app.ranker_versions
                           (version, status, source, ranker, artifact_dir, manifest, metrics, trained_on,
                            feedback_cutoff, previous_version, activated_at)
                           VALUES (%s, %s, 'RETRAINED', %s, %s, %s::jsonb, %s::jsonb, %s::jsonb, %s, %s, %s)""",
                        (version, "ACTIVE" if promoted else "REJECTED", active.ranker, str(out_dir),
                         json.dumps(manifest, ensure_ascii=False), json.dumps(outcome.metrics),
                         json.dumps(outcome.trained_on), p.cutoff, active_version if promoted else None,
                         now if promoted else None))
                _finish(cur, job_id, outcome.status, checks=checks, metrics={**outcome.metrics,
                                                                             "trained_on": outcome.trained_on},
                        message=outcome.message, model_version=version, active_version=active_version)
            conn.commit()
        log.info("Ranker job %s: %s %s %s", job_id, outcome.status, version or "", outcome.metrics)
        return {"status": outcome.status, "version": version}
    except Exception as exc:
        log.exception("Ranker job %s failed", job_id)
        with psycopg.connect(database_url) as conn:
            conn.execute("""UPDATE route_app.ranker_jobs SET status = 'FAILED', message = %s, finished_at = now()
                            WHERE id = %s""", (f"{type(exc).__name__}: {exc}"[:1000], job_id))
        return {"status": FAILED, "version": None}
