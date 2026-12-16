"""Immutable configuration and request parameters."""
from dataclasses import dataclass, field
import os
from typing import Optional
try:
    from dotenv import load_dotenv
except ImportError:  # pragma: no cover
    load_dotenv = None


@dataclass(frozen=True)
class DBConfig:
    user: str = "postgres"
    password: str = "123456"
    host: str = "localhost"
    port: int = 5432
    database: str = "running_route"

    @classmethod
    def from_env(cls) -> "DBConfig":
        if load_dotenv is not None:
            load_dotenv()
        return cls(
            user=os.getenv("DB_USER", "postgres"),
            password=os.getenv("DB_PASSWORD", "123456"),
            host=os.getenv("DB_HOST", "localhost"),
            port=int(os.getenv("DB_PORT", "5432")),
            database=os.getenv("DB_NAME", "running_route"),
        )


@dataclass(frozen=True)
class AlgorithmConfig:
    r_min: float = 30.0
    search_radius_factor: float = 0.75
    max_candidates: int = 5
    beam_width: int = 5
    max_children_per_parent: int = 2
    max_depth: int = 10
    max_routes: int = 10
    time_limit_s: float = 10.0
    waypoint_count: int = 4
    a1_scales: tuple[float, ...] = (1.0, .95, 1.05, .90, 1.10, .85, 1.15, .80, 1.20)
    jitter: bool = True
    eta: float = 1.3
    diversity_enabled: bool = False


@dataclass(frozen=True)
class GenerationPolicy:
    """Chính sách v28-Lite: tìm nhiều ứng viên rồi chọn tập route ít trùng, ít rẽ vụn.

    Giá trị mặc định: quyết định nấc 1 (experiments/v28/nac1/decisions.md) và lần chỉnh trên pool B30
    (experiments/v28/nac2/tuning_b30.txt): θ0 = 0,5; trọng số rẽ vụn 2; bảo đảm 5 route.
    Nấc 4 (experiments/v28/nac4/ablation_b30.txt): chỉ bật A2 tránh đoạn đã dùng (λ = 1); các cơ chế khác tắt.
    Khi chạy cả A1 và A2, route được chọn CHUNG từ pool của hai thuật toán (v28.generate_route_set).
    Lõi tìm kiếm A1/A2 không đổi; policy "v27" không dùng lớp này.
    """
    version: str = "v28-3"
    candidate_pool_size: int = 20                         # số ứng viên tối đa mỗi thuật toán tìm
    overlap_thresholds: tuple[float, ...] = (0.5, 0.6, 0.7)  # ngưỡng độ trùng core, nới dần
    core_trim_m: float = 300.0                            # bỏ 300 m đầu/cuối khi tính độ trùng core
    min_routes: int = 5                                   # dưới mức này: nhận thêm route trùng ít nhất (gắn cờ)
    short_turn_weight: float = 2.0                        # trọng số cặp rẽ vụn thật trên km
    short_turn_norm_per_km: float = 3.87                  # p90 đo ở nấc 1
    minor_road_weight: float = 0.25                       # trọng số tỷ lệ đường nhỏ
    minor_highways: tuple[str, ...] = ("service",)
    # Nấc 4 — can thiệp tìm kiếm (0 = tắt, tức v28-Lite). Xem gen_road/search_policy.py.
    a1_reuse_penalty: float = 0.0
    a2_reuse_penalty: float = 1.0                         # chốt 18/11 (ablation B30, biến thể P2)
    junction_penalty_m: float = 0.0
    a1_waypoint_novelty: float = 0.0

    def __post_init__(self) -> None:
        if self.candidate_pool_size < 1:
            raise ValueError("candidate_pool_size must be >= 1")
        if not self.overlap_thresholds or list(self.overlap_thresholds) != sorted(self.overlap_thresholds):
            raise ValueError("overlap_thresholds must be a nonempty increasing sequence")


POLICIES = ("v27", "v28")


@dataclass(frozen=True)
class RouteParams:
    """Per-request values; optional fields override AlgorithmConfig in tests."""
    d_target: float
    tolerance: float = 0.15
    r_search: Optional[float] = None
    config: AlgorithmConfig = field(default_factory=AlgorithmConfig)
    seed: int = 17

    def __post_init__(self) -> None:
        if self.d_target <= 0:
            raise ValueError("d_target must be positive")
        if not 0 <= self.tolerance < 1:
            raise ValueError("tolerance must be in [0, 1)")
        if self.r_search is not None and self.r_search <= 0:
            raise ValueError("r_search must be positive")

    @property
    def d_min(self) -> float:
        return self.d_target * (1.0 - self.tolerance)

    @property
    def d_max(self) -> float:
        return self.d_target * (1.0 + self.tolerance)

    @property
    def effective_r_search(self) -> float:
        return self.r_search if self.r_search is not None else self.d_target * self.config.search_radius_factor
