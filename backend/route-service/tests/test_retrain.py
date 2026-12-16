"""Job huấn luyện lại core_B: ngưỡng, nhãn phản hồi thật, tập giữ lại theo người, huấn luyện + so sánh, lưu phiên bản."""
from datetime import datetime, timedelta, timezone

import numpy as np
import pandas as pd
import pytest

from app.core.config import RankerSettings
from app.ml import retrain as R
from app.ml.ranker_input import INPUT_COLUMNS
from app.ml.ranker_registry import DEFAULT_BASELINE_DIR, read_manifest
from ranking import stage_b as B
from ranking.scorer import RouteRanker

NOW = datetime(2026, 11, 27, 2, 0, tzinfo=timezone.utc)
CFG = RankerSettings()


def feedback(n, users, start=NOW - timedelta(days=1)):
    return [{"user_id": f"u{i % users}", "rated_at": start + timedelta(minutes=i)} for i in range(n)]


# ---------- ngưỡng ----------

def test_plan_requires_all_three_thresholds():
    p = R.plan(feedback(100, 10), NOW - timedelta(days=7), NOW, CFG)
    assert p.ready and p.cutoff == NOW - timedelta(days=1) + timedelta(minutes=99)
    assert not R.plan(feedback(99, 10), NOW - timedelta(days=8), NOW, CFG).ready
    assert not R.plan(feedback(150, 9), NOW - timedelta(days=8), NOW, CFG).ready
    short = R.plan(feedback(150, 12), NOW - timedelta(days=6, hours=23), NOW, CFG)
    assert not short.ready and short.checks["days_since_last"]["ok"] is False
    assert short.checks["new_feedback"]["ok"] and short.checks["new_users"]["ok"]
    assert R.plan(feedback(100, 10), None, NOW, CFG).ready   # chưa từng huấn luyện / kích hoạt: không chặn theo ngày
    empty = R.plan([], NOW - timedelta(days=30), NOW, CFG)
    assert not empty.ready and empty.cutoff is None


# ---------- nhãn và chia tập ----------

def test_real_gain():
    assert R.real_gain(True, 5, 1.0, 0.9) == 4
    assert R.real_gain(True, 5, 0.5, 0.9) == 3        # chạy chưa xong: trừ 1
    assert R.real_gain(True, 1, 0.4, 0.9) == 0        # không âm
    assert R.real_gain(True, 3, None, 0.9) == 1
    assert R.real_gain(False, None, None, 0.9) == R.UNCHOSEN_GAIN


def test_holdout_is_stable_and_near_fraction():
    users = [f"user-{i}" for i in range(2000)]
    held = [R.is_holdout(u, "seed", 0.3) for u in users]
    assert held == [R.is_holdout(u, "seed", 0.3) for u in users]
    assert 0.26 < sum(held) / len(held) < 0.34
    assert not any(R.is_holdout(u, "seed", 0.0) for u in users)


def _snapshot(rng):
    return {"ix_distance_abs_error_ratio": float(rng.uniform(0, 0.12)),
            "route_intersection_density_per_km": float(rng.uniform(6, 25)),
            "route_crossings_per_km": float(rng.uniform(0, 6)),
            "route_dedicated_path_ratio": float(rng.uniform(0, 0.4)),
            "route_circularity": float(rng.uniform(0.05, 0.6)),
            "route_green_blue_exposure_ratio": float(rng.uniform(0, 0.4)),
            "route_major_road_ratio": float(rng.uniform(0, 0.6)),
            "route_turn_density_per_km": float(rng.uniform(2, 12)),
            "user_prefer_fewer_turns": None, "user_prefer_low_intersections": None, "user_avoid_busy_roads": None}


def app_feedback(n_users=30, per_user=6, seed=7):
    """Người dùng app giả: luôn chọn tuyến ít đường lớn nhất và chấm 5 sao."""
    rng = np.random.default_rng(seed)
    fb, shown = [], {}
    for u in range(n_users):
        for k in range(per_user):
            request_id = f"r-{u}-{k}"
            routes = [{"route_id": f"{request_id}-{j}", "rank": j + 1, "ranker_input": _snapshot(rng)}
                      for j in range(5)]
            best = min(routes, key=lambda r: r["ranker_input"]["route_major_road_ratio"])
            shown[request_id] = routes
            fb.append({"request_id": request_id, "user_id": f"user-{u}", "route_id": best["route_id"], "rating": 5,
                       "completion_ratio": 1.0})
    return fb, shown


def test_build_real_groups():
    fb, shown = app_feedback(n_users=2, per_user=1)
    fb.append({"request_id": "r-0-0", "user_id": "user-0", "route_id": "not-shown", "rating": 4,
               "completion_ratio": 1.0})
    df = R.build_real_groups(fb, shown, 0.9)
    assert len(df) == 10 and df.session_id.nunique() == 2      # lượt có tuyến không hiển thị bị bỏ
    assert sorted(df.groupby("session_id").gain.apply(list).iloc[0]) == [1, 1, 1, 1, 4]
    assert list(df.columns[-len(INPUT_COLUMNS):]) == list(INPUT_COLUMNS)
    assert df.display_position.iloc[0] == "01"


def test_sessions_with_missing_required_features_are_dropped():
    fb, shown = app_feedback(n_users=2, per_user=1)
    shown["r-0-0"][2]["ranker_input"]["route_crossings_per_km"] = None
    shown["r-1-0"][2]["ranker_input"]["route_circularity"] = None     # được phép thiếu
    df = R.complete_sessions(R.build_real_groups(fb, shown, 0.9))
    assert set(df.session_id) == {"app:r-1-0"}


# ---------- huấn luyện, so sánh, lưu ----------

@pytest.fixture(scope="module")
def survey():
    return R.load_survey()


@pytest.fixture(scope="module")
def baseline():
    return RouteRanker.load(DEFAULT_BASELINE_DIR)


def test_survey_dataset_is_the_team_dataset(survey):
    assert survey.participant_id.nunique() == 20 and survey.session_id.nunique() == 198 and len(survey) == 1555


def test_locked_code_and_parameters():
    R.check_locked_code()
    assert (B.HYBRID_ALPHA, B.HYBRID_N_TREES) == (10, 50)


def test_retraining_on_survey_only_reproduces_team_model(survey, baseline):
    """Cùng dữ liệu, cùng tham số khóa → mô hình của nhóm.

    Nhóm huấn luyện trên Windows. Bước lấy mẫu cặp của LambdaRank dùng std::shuffle, khác nhau giữa MSVC và libstdc++:
    trên Windows kết quả trùng khít (đã kiểm: sai khác 0), trên Linux (Docker) là một mô hình khác cùng chất lượng.
    """
    import sys
    import xgboost as xgb
    from scipy.stats import spearmanr
    from ranking import preprocess as P
    train = R._ordered(survey)
    s = baseline.engine.score(train)["S"].to_numpy(dtype=float)
    X = P.encode(train, baseline.spec, baseline.feature_set)
    model = B.train_hybrid(xgb, X, train["gain"].to_numpy(), train["session_id"], s, B.HYBRID_ALPHA, B.HYBRID_N_TREES)
    mine = B.predict_hybrid(model, X, s, B.HYBRID_ALPHA)
    team = baseline.score(train)["score"].to_numpy()
    if sys.platform == "win32":
        np.testing.assert_allclose(mine, team, atol=1e-5)
        return
    assert spearmanr(mine, team).statistic > 0.95
    assert abs(R.ndcg3(mine, train)[0] - R.ndcg3(team, train)[0]) <= 0.03


def test_train_and_compare_promotes_when_not_worse(survey, baseline):
    fb, shown = app_feedback()
    real = R.build_real_groups(fb, shown, 0.9)
    out = R.train_and_compare(survey, real, baseline, CFG)
    assert out.status in (R.PROMOTED, R.REJECTED)
    m = out.metrics
    assert m["holdout_sessions_scored"] > 0
    assert out.trained_on["holdout_users"] > 0 and out.trained_on["app_users"] > 0
    assert out.trained_on["holdout_users"] + out.trained_on["app_users"] == 30
    expected = R.PROMOTED if m["ndcg3_candidate"] >= m["ndcg3_active"] - CFG.max_ndcg3_drop else R.REJECTED
    assert out.status == expected
    # người dùng giả rất nhất quán (luôn chọn ít đường lớn): mô hình học thêm phải không kém
    assert out.status == R.PROMOTED
    again = R.train_and_compare(survey, real, baseline, CFG)
    assert again.metrics == m                                  # tất định


def test_rejects_when_candidate_is_much_worse(survey, baseline):
    fb, shown = app_feedback()
    real = R.build_real_groups(fb, shown, 0.9)
    strict = CFG.model_copy(update={"max_ndcg3_drop": -1.0})   # bắt bản mới hơn bản đang chạy 1 điểm NDCG: không thể
    assert R.train_and_compare(survey, real, baseline, strict).status == R.REJECTED


def test_no_holdout_means_rejected(survey, baseline):
    fb, shown = app_feedback(n_users=3, per_user=2)
    real = R.build_real_groups(fb, shown, 0.9)
    out = R.train_and_compare(survey, real, baseline, CFG.model_copy(update={"holdout_fraction": 0.0}))
    assert out.status == R.REJECTED and out.model is None


def test_write_version_is_loadable(tmp_path, survey, baseline):
    fb, shown = app_feedback()
    out = R.train_and_compare(survey, R.build_real_groups(fb, shown, 0.9), baseline, CFG)
    version = R.new_version(NOW)
    assert version == "core_B-r20261127T020000Z"
    path, manifest = R.write_version(tmp_path, version, out.model, baseline, read_manifest(DEFAULT_BASELINE_DIR), out)
    loaded = RouteRanker.load(path)
    assert loaded.ranker == "core_B" and manifest["evaluation"] == out.metrics
    sample = R._ordered(survey).head(16)
    from ranking import preprocess as P
    s = baseline.engine.score(sample)["S"].to_numpy(dtype=float)
    direct = B.predict_hybrid(out.model, P.encode(sample, baseline.spec, baseline.feature_set), s, B.HYBRID_ALPHA)
    np.testing.assert_allclose(loaded.score(sample)["score"], direct, atol=1e-6)
