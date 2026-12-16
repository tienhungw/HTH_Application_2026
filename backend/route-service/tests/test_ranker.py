"""Bộ xếp hạng của nhóm trong route-service: gói triển khai, đầu vào 11 cột, phần giải thích, dự phòng Fuzzy."""
import math

import numpy as np
import pandas as pd
import pytest

from app.ml import ranker_input as RI
from app.ml.ranker_registry import DEFAULT_BASELINE_DIR, RankerRegistry, baseline_version, score
from app.services.context_service import check_frozen_versions
from ranking.scorer import RouteRanker

V3 = {"distance_error_ratio": 0.02, "intersection_density_per_km": 12.0, "dedicated_path_ratio": 0.1,
      "circularity": 0.3, "major_road_ratio": 0.2, "turn_density_per_km": 6.0, "route_length_m": 5100.0}
CONTEXT = {"crossings_per_km": 1.2, "green_blue_exposure_ratio": 0.15, "signals_per_km": 0.4}


@pytest.fixture(scope="module")
def active():
    return RankerRegistry().load_baseline_only()


def test_baseline_package_loads_and_verifies_hashes():
    ranker = RouteRanker.load(DEFAULT_BASELINE_DIR)
    assert ranker.ranker == "core_B" and ranker.alpha == 10 and ranker.n_trees == 50
    assert ranker.required_columns == list(RI.INPUT_COLUMNS)
    assert baseline_version(RankerRegistry().baseline_manifest()) == "core_B-20261118T193820Z"


def test_baseline_rejects_modified_file(tmp_path):
    import json
    import shutil
    deploy = tmp_path / "deploy"
    shutil.copytree(DEFAULT_BASELINE_DIR, deploy)
    manifest = json.loads((deploy / "deployment.json").read_text(encoding="utf-8"))
    model = deploy / "xgb_core_B_final.json"
    model.write_bytes(model.read_bytes() + b" ")
    manifest["files"]["model"]["path"] = str(model)
    (deploy / "deployment.json").write_text(json.dumps(manifest), encoding="utf-8")
    with pytest.raises(RuntimeError, match="mã băm"):
        RouteRanker.load(deploy)


def test_reproduces_team_example_request():
    """ranking/deploy/example_request.csv: kết quả của nhóm sau step10, để backend đối chiếu khi tích hợp."""
    expected = pd.read_csv(DEFAULT_BASELINE_DIR / "example_request.csv", encoding="utf-8-sig")
    ranker = RouteRanker.load(DEFAULT_BASELINE_DIR)
    shuffled = expected[["route_id", *ranker.required_columns]].sample(frac=1.0, random_state=3)
    ranked = ranker.rank(shuffled)
    assert list(ranked["route_id"]) == list(expected["route_id"])
    np.testing.assert_allclose(ranked["fuzzy_S"], expected["fuzzy_S"], atol=1e-9)
    np.testing.assert_allclose(ranked["score"], expected["score"], atol=1e-5)
    assert list(ranked["rank"]) == list(expected["rank"])


def test_feature_pipeline_matches_frozen_versions():
    check_frozen_versions()


def test_input_row_maps_v3_and_context_columns():
    row = RI.input_row(V3, CONTEXT, None)
    assert row["ix_distance_abs_error_ratio"] == 0.02
    assert row["route_intersection_density_per_km"] == 12.0
    assert row["route_crossings_per_km"] == 1.2
    assert row["route_green_blue_exposure_ratio"] == 0.15
    assert row["route_turn_density_per_km"] == 6.0
    # không khai báo → None, KHÔNG phải False
    assert row["user_prefer_fewer_turns"] is None and row["user_avoid_busy_roads"] is None
    assert set(row) == set(RI.INPUT_COLUMNS)
    prefs = RI.input_row(V3, CONTEXT, {"prefer_fewer_turns": False, "avoid_busy_roads": True})
    assert prefs["user_prefer_fewer_turns"] is False and prefs["user_avoid_busy_roads"] is True
    assert prefs["user_prefer_low_intersections"] is None
    missing = RI.input_row({**V3, "circularity": None, "turn_density_per_km": float("nan")}, None, None)
    assert missing["route_circularity"] is None and missing["route_turn_density_per_km"] is None
    assert missing["route_crossings_per_km"] is None


def test_breakdown_is_the_fuzzy_score(active):
    rows = [RI.input_row(V3, CONTEXT, None), RI.input_row({**V3, "major_road_ratio": 0.6}, CONTEXT, None)]
    scored = score(active, RI.frame(rows, ["a", "b"]))
    assert scored.scoring_mode == "CORE_B"
    for i, row in enumerate(rows):
        b = RI.breakdown(scored.fuzzy.iloc[i], row, active.ranker.engine.rules)
        # người dùng không muốn ít rẽ (None) → C07 trọng số 0, không nêu
        assert "fewTurns" not in b
        assert set(b) == {"distanceMatch", "fewIntersections", "dedicatedPaths", "roundShape", "greenBlue",
                          "fewMajorRoads"}
        assert math.isclose(sum(v["weight"] for v in b.values()), 1.0, abs_tol=1e-3)
        weighted = sum(v["score"] * v["weight"] for v in b.values())
        assert math.isclose(weighted, float(scored.fuzzy["S"].iloc[i]), abs_tol=1e-3)
    assert scored.scores[0] > scored.scores[1]   # nhiều đường lớn hơn → điểm thấp hơn


def test_preferences_change_weights(active):
    rows = [RI.input_row(V3, CONTEXT, {"prefer_fewer_turns": True, "avoid_busy_roads": True})]
    scored = score(active, RI.frame(rows, ["a"]))
    b = RI.breakdown(scored.fuzzy.iloc[0], rows[0], active.ranker.engine.rules)
    assert "fewTurns" in b
    # C19: 2 × 1,5 = 3 trên Σ = C01 3 + C08 2 + C09 1 + C10 1 + C17 2 + C19 3 + C07 2 = 14
    assert b["fewMajorRoads"]["weight"] == pytest.approx(3.0 / 14.0, abs=1e-3)


def test_one_way_without_circularity_still_uses_core_b(active):
    rows = [RI.input_row({**V3, "circularity": None}, CONTEXT, None), RI.input_row(V3, CONTEXT, None)]
    scored = score(active, RI.frame(rows, ["a", "b"]))
    assert scored.scoring_mode == "CORE_B"
    b = RI.breakdown(scored.fuzzy.iloc[0], rows[0], active.ranker.engine.rules)
    assert "roundShape" not in b


def test_missing_context_falls_back_to_fuzzy(active):
    rows = [RI.input_row(V3, None, None), RI.input_row({**V3, "major_road_ratio": 0.6}, None, None)]
    scored = score(active, RI.frame(rows, ["a", "b"]))
    assert scored.scoring_mode == "FUZZY"
    np.testing.assert_allclose(scored.scores, scored.fuzzy["S"].to_numpy())
    b = RI.breakdown(scored.fuzzy.iloc[0], rows[0], active.ranker.engine.rules)
    assert "greenBlue" not in b and "fewIntersections" in b   # C08 vẫn có mật độ giao lộ


def test_highlight_keys():
    b = {"distanceMatch": {"score": 0.95, "weight": 0.2}, "fewMajorRoads": {"score": 0.7, "weight": 0.13},
         "greenBlue": {"score": 0.7, "weight": 0.2}, "roundShape": {"score": 0.5, "weight": 0.07}}
    assert RI.highlight_keys(b, 0.6, 3) == ["highlight.distanceMatch", "highlight.greenBlue", "highlight.fewMajorRoads"]
    assert RI.highlight_keys(b, 0.8, 3) == ["highlight.distanceMatch"]
    assert RI.highlight_keys({}, 0.6, 3) == []
