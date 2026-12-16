"""Cấu hình đọc từ biến môi trường (pydantic-settings)."""
from functools import lru_cache

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class RankerSettings(BaseSettings):
    """Xếp hạng core_B của nhóm (ranking/deploy) và job kiểm tra / huấn luyện lại. Ghi đè bằng biến ROUTE_RANKER_*."""
    model_config = SettingsConfigDict(env_prefix="ROUTE_RANKER_", extra="ignore")

    # Thư mục phiên bản huấn luyện lại (volume route-models)
    models_dir: str = "models"
    # Job 02:00 giờ Việt Nam: chỉ kiểm tra ngưỡng, đủ mới huấn luyện lại
    schedule_cron: str = "0 2 * * *"
    min_new_feedback: int = 100       # lượt phản hồi hợp lệ mới từ lần huấn luyện trước
    min_new_users: int = 10           # số người khác nhau trong các lượt mới đó
    min_days_since_last: int = 7      # số ngày từ lần huấn luyện trước (hoặc từ khi bản đang chạy được kích hoạt)
    # Thay mô hình khi NDCG@3 trên tập giữ lại theo người >= bản đang chạy − mức này
    max_ndcg3_drop: float = 0.02
    # Tỉ lệ người dùng app được giữ lại để đánh giá (băm user_id, cố định qua mọi lần chạy)
    holdout_fraction: float = 0.3
    holdout_seed: str = "route-ranker-holdout-v1"
    job_lock_ttl_s: int = 3600
    # "Chạy xong" khi quãng đường đã chạy / độ dài tuyến >= mức này
    completed_min_ratio: float = 0.9
    # Hiển thị: thành phần Fuzzy đạt từ mức này mới được nêu trong highlights
    highlight_min_score: float = 0.6
    highlight_count: int = 3


class Settings(BaseSettings):
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")

    app_name: str = "route-service"
    database_url: str = "postgresql://postgres:postgres@localhost:5432/route_db"
    db_pool_min: int = 2
    db_pool_max: int = 8
    redis_url: str = "redis://localhost:6379/0"
    internal_api_token: str = "change-me"
    openweather_api_key: str = ""
    openweather_base_url: str = "https://api.openweathermap.org/data/2.5"
    user_service_url: str = "http://localhost:8082"
    running_service_url: str = "http://localhost:8086"

    # Sinh tuyến (gen_road của nhóm). v28: mỗi thuật toán tìm pool ứng viên rồi chọn CHUNG tập ít trùng nhau;
    # v27: như bản khảo sát (không chọn tập). Thời gian là ngân sách của MỖI thuật toán (A1, A2 chạy song song).
    route_generation_policy: str = "v28"
    route_algo_time_limit_s: float = 3.5
    route_max_routes: int = 10
    route_tolerance: float = 0.10
    route_retry_tolerance: float = 0.20
    generation_workers: int = 2
    max_concurrent_generations: int = 2
    generation_queue_timeout_s: float = 3.0
    suggestions_shown: int = 5
    # Thời gian trả lời mục tiêu; vượt thì log WARN kèm thời gian từng bước
    target_response_ms: int = 5000
    # Ngoài khung bao dữ liệu thêm lề này (độ) vẫn coi là trong vùng, để select_start báo lỗi 500 m
    coverage_margin_deg: float = 0.005
    # false: không nạp đồ thị lúc khởi động (test API không cần DB)
    graph_preload: bool = True

    # Mục tiêu calo
    default_speed_kmh: float = 8.0
    min_speed_kmh: float = 5.0
    max_speed_kmh: float = 20.0
    min_goal_distance_m: float = 1000.0
    max_goal_distance_m: float = 30000.0
    pace_timeout_s: float = 1.0
    user_timeout_s: float = 2.0

    # Thời tiết
    weather_timeout_s: float = 2.0
    weather_cache_ttl_s: int = 900
    weather_cell_deg: float = 0.05
    timezone: str = "Asia/Ho_Chi_Minh"

    ranker: RankerSettings = Field(default_factory=RankerSettings)
    # Thư mục gói triển khai của nhóm (deployment.json + mô hình); rỗng = ranking/deploy trong mã nguồn
    ranker_baseline_dir: str = ""

    # Kafka: nhận run.rated (phản hồi để huấn luyện lại), auth.user-deleted
    kafka_bootstrap_servers: str = "localhost:29092"
    kafka_enabled: bool = True
    kafka_group_id: str = "route-service"
    # Job kiểm tra ngưỡng / huấn luyện lại 02:00; tắt trong test
    scheduler_enabled: bool = True


@lru_cache
def get_settings() -> Settings:
    return Settings()
