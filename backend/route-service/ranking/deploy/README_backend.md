# Gói triển khai xếp hạng lộ trình

- Mô hình: **core_B** — 10 · S + hiệu chỉnh XGBoost (50 cây) trên 11 đặc trưng Core.
- Lý do chọn (quy tắc C07 của protocol 03c.3e): core_B không kém hơn fuzzy; full_B không đạt điều kiện.
- Chất lượng: xem `ranking/data/step09/step09_manifest.json` và báo cáo step09 (đánh giá bỏ-một-người). Bước step10 không tạo số đánh giá.

## Cách gọi

```python
from ranking.scorer import RouteRanker

ranker = RouteRanker.load()   # nạp một lần khi khởi động; tự kiểm tra mã băm các file
ranked = ranker.rank(candidates_df)   # candidates_df: mỗi dòng một route ứng viên của CÙNG một yêu cầu
# ranked có thêm cột fuzzy_S, score, rank (1 = tốt nhất), đã sắp theo rank
```

## Cột đầu vào bắt buộc

- `ix_distance_abs_error_ratio`
- `route_intersection_density_per_km`
- `route_crossings_per_km`
- `route_dedicated_path_ratio`
- `route_circularity`
- `route_green_blue_exposure_ratio`
- `route_major_road_ratio`
- `route_turn_density_per_km`
- `user_prefer_fewer_turns`
- `user_prefer_low_intersections`
- `user_avoid_busy_roads`

Quy ước (giống dữ liệu huấn luyện):
- `ix_distance_abs_error_ratio` = |chiều dài route − cự ly yêu cầu| / cự ly yêu cầu.
- Đặc trưng `route_*` lấy từ `route_features_v3` và `route_context_v1` đúng mã băm cấu hình đã đóng băng.
- Sở thích (`user_prefer_*`, `user_avoid_busy_roads`): True / False; người dùng không khai báo → `None` (KHÔNG điền False).
- `user_perceived_fitness_level`: 1–5 hoặc `None`. `user_experience_level`: BEGINNER / INTERMEDIATE / ADVANCED.
- `requested_goal`: EASY_RUN / ENDURANCE / FITNESS / SPEED / OTHER. `requested_intensity`: LOW / MODERATE / HIGH.
- Giá trị phân loại ngoài danh sách → hàm báo lỗi (không tự đổi thành giá trị khác).

## File cần có trên máy chủ

- `config/fuzzy_mf_v1.json`
- `config/fuzzy_rules_v1.json`
- `fuzzy/engine.py`
- `ranking/deploy/xgb_core_B_final.json`
- `ranking/config/xgb_preprocess_v1.json`
- `ranking/preprocess.py`
- `ranking/scorer.py`, `ranking/__init__.py`, `fuzzy/__init__.py`, `ranking/deploy/deployment.json`

`example_request.csv` là một yêu cầu mẫu kèm kết quả xếp hạng để đối chiếu sau khi tích hợp.
