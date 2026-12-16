from __future__ import annotations
from typing import Any
from .config import MAJOR_HIGHWAYS, DEDICATED_HIGHWAYS, PATH_FOOT_ALLOWED

def _norm(value: Any) -> str:
    return str(value).strip().lower() if value is not None else ""


def _road_type(highway: Any, foot: Any) -> tuple[bool, bool, bool]:
    h, f = _norm(highway), _norm(foot)
    dedicated = h in DEDICATED_HIGHWAYS or (h == "path" and f in PATH_FOOT_ALLOWED)
    return dedicated, h in MAJOR_HIGHWAYS, h == "residential"



def compute_road_features(ordered_records: list[dict[str, Any]], ordered_lengths: list[float]) -> dict[str, float]:
    total_db = sum(ordered_lengths)
    type_lengths = [0.0, 0.0, 0.0]
    sidewalk_known_length = 0.0
    for record, length in zip(ordered_records, ordered_lengths):
        sidewalk = _norm(record.get("sidewalk"))
        if sidewalk and sidewalk not in {"unknown", "null", "none"}:
            sidewalk_known_length += length
        for j, matched in enumerate(_road_type(record["highway"], record["foot"])):
            if matched:
                type_lengths[j] += length
    return {
        "dedicated_path_ratio": type_lengths[0] / total_db,
        "major_road_ratio": type_lengths[1] / total_db,
        "residential_road_ratio": type_lengths[2] / total_db,
        "sidewalk_known_ratio": sidewalk_known_length / total_db,
    }
