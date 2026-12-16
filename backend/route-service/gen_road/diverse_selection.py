"""Chọn tập route đa dạng từ pool ứng viên (v28).

Đầu vào: danh sách ứng viên theo thứ tự tìm thấy, mỗi ứng viên có
  score : điểm xếp hạng (càng nhỏ càng tốt)
  core  : dict đoạn vật lý -> chiều dài phần core (route_diversity.kept_lengths(..., trim_m))
  loop  : khóa chống trùng không phụ thuộc chiều đi (route_diversity.same_loop_key)

Thuật toán (xác định, không ngẫu nhiên):
  1. Bỏ ứng viên cùng vòng với một ứng viên đứng trước (kể cả vòng đi ngược chiều).
  2. Sắp theo (score, thứ tự tìm thấy).
  3. Với từng ngưỡng θ tăng dần: duyệt các ứng viên chưa chọn, nhận nếu độ trùng core với MỌI route
     đã chọn <= θ; dừng khi đủ max_routes. Route chọn ở ngưỡng thấp được giữ và đứng trước,
     nên K route đầu luôn là K route đa dạng nhất tìm được.
  4. Nếu vẫn dưới min_routes mà còn ứng viên: nhận thêm ứng viên có độ trùng lớn nhất với tập đã chọn
     là nhỏ nhất, gắn cờ relaxed.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Sequence

from .route_diversity import overlap


@dataclass
class Selected:
    index: int          # vị trí trong danh sách ứng viên ban đầu
    threshold: float    # ngưỡng tại đó route được nhận (1.0 nếu nhận ở bước 4)
    relaxed: bool
    max_overlap: float  # độ trùng core lớn nhất với các route đã chọn trước nó


def select_diverse(candidates: Sequence, *, max_routes: int, thresholds: Sequence[float],
                   min_routes: int = 2) -> tuple[list[Selected], dict]:
    seen, unique = set(), []
    for i, cand in enumerate(candidates):
        if cand.loop in seen:
            continue
        seen.add(cand.loop)
        unique.append(i)
    order = sorted(unique, key=lambda i: (candidates[i].score, i))
    chosen: list[Selected] = []
    taken: set[int] = set()

    def worst(i: int) -> float:
        return max((overlap(candidates[i].core, candidates[s.index].core) for s in chosen), default=0.0)

    for theta in thresholds:
        if len(chosen) >= max_routes:
            break
        for i in order:
            if len(chosen) >= max_routes:
                break
            if i in taken:
                continue
            w = worst(i)
            if w <= theta:
                chosen.append(Selected(i, float(theta), False, w))
                taken.add(i)
    while len(chosen) < min(min_routes, max_routes):
        rest = [i for i in order if i not in taken]
        if not rest:
            break
        best = min(rest, key=lambda i: (worst(i), candidates[i].score, i))
        chosen.append(Selected(best, 1.0, True, worst(best)))
        taken.add(best)
    info = dict(pool_size=len(candidates), pool_unique=len(unique), selected=len(chosen),
                threshold_used=max((s.threshold for s in chosen), default=None),
                diversity_relaxed=any(s.relaxed for s in chosen))
    return chosen, info
