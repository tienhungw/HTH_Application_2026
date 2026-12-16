"""Persist the 17 route features as typed PostgreSQL columns.

Requires sql/migrate_route_features_to_columns.sql. The caller owns the transaction.
"""
from __future__ import annotations

import json
import math
from collections.abc import Mapping, Sequence

from .config import FEATURE_NAMES, FeatureExtractionError

# The geometry area/circularity features can be undefined for self-intersecting loops;
# radius features are undefined for open one-way routes (require_closed=False).
_NULLABLE = frozenset({"enclosed_area_m2", "circularity", "mean_radius_m", "max_radius_m"})
_COLUMNS = ("route_id", "feature_version", "config_hash", *FEATURE_NAMES,
            "extraction_config", "diagnostics")


def _json(value: object) -> str:
    return json.dumps(value, ensure_ascii=False, allow_nan=False, sort_keys=True)


def _prepare_row(result: Mapping) -> tuple:
    features = result["features"]
    missing = set(FEATURE_NAMES) - set(features)
    extra = set(features) - set(FEATURE_NAMES)
    if missing or extra:
        raise FeatureExtractionError(f"Feature schema mismatch: missing={sorted(missing)}, extra={sorted(extra)}")

    values = []
    for name in FEATURE_NAMES:
        value = features[name]
        if value is None:
            if name not in _NULLABLE:
                raise FeatureExtractionError(f"Non-nullable feature {name} is NULL")
        elif isinstance(value, bool) or not isinstance(value, (int, float)) or not math.isfinite(value):
            raise FeatureExtractionError(f"Invalid numeric feature {name}: {value!r}")
        values.append(value)

    version = result["feature_version"]
    hash_value = result["config_hash"]
    if not version or not isinstance(hash_value, str) or len(hash_value) != 64:
        raise FeatureExtractionError("Invalid feature_version or config_hash")

    return (str(result["route_id"]), version, hash_value, *values,
            _json(result["extraction_config"]), _json(result.get("diagnostics", {})))


def save_feature_results(cursor, results: Sequence[Mapping]) -> None:
    """Upsert all 17 features, preserving version+configuration identity.

    No commit here: the calling DB context controls commit/rollback.
    """
    if not results:
        return
    rows = [_prepare_row(result) for result in results]
    placeholders = ["%s::uuid", "%s", "%s"] + ["%s"] * len(FEATURE_NAMES) + ["%s::jsonb", "%s::jsonb"]
    assignments = [f"{name} = EXCLUDED.{name}" for name in FEATURE_NAMES]
    assignments += ["extraction_config = EXCLUDED.extraction_config",
                    "diagnostics = EXCLUDED.diagnostics", "extracted_at = NOW()"]
    sql = ("INSERT INTO road_network.route_features (" + ", ".join(_COLUMNS) + ") "
           "VALUES (" + ", ".join(placeholders) + ") "
           "ON CONFLICT (route_id, feature_version, config_hash) DO UPDATE SET "
           + ", ".join(assignments))
    cursor.executemany(sql, rows)
