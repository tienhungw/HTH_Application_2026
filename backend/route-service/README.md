# route-service

Gợi ý tuyến chạy bộ (Python 3.12, FastAPI, cổng 8087, database `route_db` có PostGIS). Lõi thuật toán là **bản final
của nhóm** (dự án RunningRouteSystem): sinh tuyến A1/A2 **v28-3**, đặc trưng **route_features_v3** + ngữ cảnh OSM
**route_context_v1**, xếp hạng **core_B** (10 · điểm Fuzzy S + hiệu chỉnh XGBoost 50 cây học từ khảo sát 20 người).
Phần của service: API, tuyến thẳng OW1, thời tiết, lưu ảnh chụp mỗi lần xếp hạng, job huấn luyện lại có ngưỡng.

## Cấu trúc

| Thư mục | Nội dung |
|---|---|
| `app/` | FastAPI: `api/` (router), `services/`, `repositories/`, `clients/`, `graph/graph_store.py`, `core/` |
| `gen_road/` | Mã của nhóm, bản final nguyên vẹn (A1, A2 v27-perf, chính sách v28: `v28.py`, `diverse_selection.py`, `search_policy.py`) |
| `feature_extraction/`, `database/`, `environment_pipeline/` | Mã của nhóm (v3 góc rẽ Douglas–Peucker, `context_features.py`) + chỉnh tối thiểu bên dưới |
| `fuzzy/`, `ranking/` | Bộ xếp hạng của nhóm nguyên vẹn: `scorer.RouteRanker`, `preprocess`, `stage_b`, `metrics`; `ranking/deploy/` gói triển khai core_B; `ranking/data/step07/` dữ liệu khảo sát (để huấn luyện lại) |
| `config/` | Cấu hình đã đóng băng của nhóm: `fuzzy_mf_v1.json`, `fuzzy_rules_v1.json`, `osm_context_mapping_v1.json` |
| `app/ml/` | `ranker_input.py` (11 cột đầu vào, scoreBreakdown), `ranker_registry.py` (bản đang chạy), `retrain.py` (job) |
| `migrations/` | V0 schema `road_network` của nhóm, V1–V2 bảng của service, V3 bản final (nguồn request, bảng ngữ cảnh OSM, ảnh chụp xếp hạng, phiên bản mô hình) |
| `scripts/import_road_network.py`, `scripts/import_osm_context.py` | Nạp Excel + CSV thời tiết, rồi ngữ cảnh OSM (bọc `step03d2_import_osm_context.py` của nhóm) — container `route-data-init` |
| `benchmarks/synthetic_graph.py`, `tests/test_team_v28_policy.py` | Đồ thị giả lập và test của nhóm, chạy lại trong môi trường service |
| `i18n/` | Thông báo vi/en |

Các file có mã băm trong `ranking/deploy/deployment.json` / `ranking/config/xgb_lopo_lock.json` **không được sửa**
(`.gitattributes` giữ nguyên byte): `RouteRanker.load` và job kiểm tra lại lúc chạy. Lúc khởi động service còn kiểm tra
`config_hash` của route_features_v3 và route_context_v1 trùng bản nhóm đã dùng để tạo dữ liệu huấn luyện.

Sửa tối thiểu trong mã của nhóm (không đổi kết quả với tuyến vòng):
- `database/route_persistence.py`: tách `persist_generation_with_cursor(cur, ...)` (không tự mở kết nối, trả `route_ids`
  theo thứ tự, nhận `candidates` đã loại trùng); `persist_generation` vẫn chạy như cũ.
- `database/route_edges.py`: `extract_ordered_route_edges(..., require_closed=True)`.
- `feature_extraction/`: tham số `require_closed` xuyên suốt `build_ordered_geometry` → `compute_features` →
  `extract_request_features`; `False` thì bỏ kiểm tra khép kín và `enclosed_area_m2`, `circularity`, `mean_radius_m`,
  `max_radius_m` là `None`. Vì vậy hai cột bán kính trong `route_features` cho phép NULL (bản gốc là NOT NULL).
- `database/route_persistence.py`: `request_source` của v27.1, thêm nguồn `APP` cho request từ app.
- `feature_extraction/context_features.py`: tuyến không khép kín (OW1) đếm cả node cuối khi tính điểm sang đường.

## Luồng gợi ý (API 1)

1. **Đổi mục tiêu**: `DISTANCE` dùng thẳng số mét. `CALORIES`: cân nặng từ User (`/internal/users/{id}/body-metrics`,
   thiếu → 8004), tốc độ từ Running (`/internal/runs/users/{id}/pace-profile`, lỗi hoặc ngoài 5–20 km/h → 8 km/h),
   `km = tốc độ × kcal / (MET(tốc độ) × cân nặng)`. Ví dụ 300 kcal, 60 kg, 8 km/h → 4,738 km. Ngoài 1–30 km → 8003.
   Bảng MET và cách nội suy (`app/core/met.py`) giống Running Service.
2. **Thời tiết** chạy song song với sinh tuyến (với `DISTANCE`, cân nặng/tốc độ để ước tính cũng lấy song song).
3. **Sinh tuyến** (giới hạn 2 yêu cầu cùng lúc; chờ quá 3 giây → 8008):
   - `LOOP`: A1 và A2 chạy **cùng lúc** ở hai tiến trình, mỗi bên `ROUTE_ALGO_TIME_LIMIT_S` (3,5 giây). Chính sách
     `ROUTE_GENERATION_POLICY=v28` (mặc định): mỗi thuật toán tìm tới 20 ứng viên (A2 tránh đoạn đã dùng), tiến trình
     chính **chọn chung** tối đa 10 tuyến ít trùng nhau (`gen_road.v28.select_joint`: độ trùng core ≤ 0,5 → 0,6 → 0,7,
     ưu tiên sai số cự ly nhỏ, ít rẽ vụn, ít đường service; bảo đảm 5 tuyến khi pool đủ). `v27`: như bản khảo sát.
     Không có tuyến nào → thử lại A1 với dung sai 20 %; vẫn không → 8002.
   - `ONE_WAY`: thuật toán OW1 (`app/services/one_way.py`, của service — bản của nhóm không có tuyến thẳng): Dijkstra
     với `cost = length × penalty(highway)` (primary/secondary/`*_link` 1,6; tertiary 1,2; footway/pedestrian/path
     0,85), ứng viên có độ dài thật trong ±10 %, 12 hướng × 30°, tối đa 10 tuyến, bỏ trùng khi Jaccard tập cạnh ≥ 0,85;
     ít hơn 5 tuyến thì nới dung sai 20 %.
4. **Lưu tuyến** (`persist_generation_with_cursor`, `request_source = APP`, `algorithm_version` A1V28/A2V28) →
   **đặc trưng route_features_v3** → **đặc trưng ngữ cảnh route_context_v1** (lớp ngữ cảnh nạp một lần lúc khởi động)
   → **xếp hạng** → lưu `route_app.suggestions` và `route_app.suggested_routes` (**mọi** tuyến, 5 tuyến đầu `shown`).

Đồ thị toàn khu vực (65 nghìn node) nạp một lần lúc khởi động (`app/graph/graph_store.py`, cùng câu SQL và
`is_running_accessible` như `load_subgraph`), cắt đồ thị con theo bán kính bằng chỉ mục ô lưới 0,005°.
Thời gian đo trong Docker: xem mục "Đo" bên dưới. Vượt 5 giây thì log WARN kèm thời gian từng bước.

### Xếp hạng (bộ xếp hạng của nhóm, `ranking/scorer.RouteRanker`)

Đầu vào 11 cột (`app/ml/ranker_input.py`): `ix_distance_abs_error_ratio`, `route_intersection_density_per_km`,
`route_dedicated_path_ratio`, `route_circularity`, `route_major_road_ratio`, `route_turn_density_per_km` (v3),
`route_crossings_per_km`, `route_green_blue_exposure_ratio` (ngữ cảnh), và 3 sở thích `user_prefer_fewer_turns`,
`user_prefer_low_intersections`, `user_avoid_busy_roads` lấy từ `preferences` của request (không gửi → `None`, KHÔNG
coi là false). Điểm = 10 · S + hiệu chỉnh XGBoost; `rank` sắp theo điểm này (`rankingScore`), hòa thì theo route_id.

| Tiêu chí Fuzzy | `scoreBreakdown` | Trọng số | Đặc trưng |
|---|---|---|---|
| C01 | `distanceMatch` | 3 | sai số cự ly |
| C08 | `fewIntersections` | 2 (× 1,5 khi `preferLowIntersections`) | giao lộ 0,7 + điểm sang đường 0,3 |
| C09 | `dedicatedPaths` | 1 | đường đi bộ |
| C10 | `roundShape` | 1 | độ tròn (tuyến thẳng: không có) |
| C17 | `greenBlue` | 2 | gần mảng xanh / mặt nước trong 50 m |
| C19 | `fewMajorRoads` | 2 (× 1,5 khi `avoidBusyRoads`) | đường lớn |
| C07 | `fewTurns` | 2, **chỉ khi** `preferFewerTurns` | mật độ rẽ |

`score` = Fuzzy S (0–1) = trung bình có trọng số của `scoreBreakdown`; tiêu chí trọng số 0 hoặc không có dữ liệu không
được nêu. `highlights`: tối đa 3 tiêu chí điểm cao nhất (≥ 0,6). XGBoost từ chối đầu vào (thiếu đặc trưng ngữ cảnh, vd
chưa nạp OSM) → xếp theo Fuzzy S, `scoringMode = FUZZY` thay vì `CORE_B`.

Mỗi lần xếp hạng lưu: `request_id`, `user_id`, `model_version`, `preferences`, mọi tuyến kèm `rank`, `shown`,
`ranker_input` (11 cột lúc xếp hạng), `fuzzy_s`, `final_score`. Phản hồi (`run.rated` từ Running): tuyến được chọn,
`completion_ratio`, `counted`, số sao → `route_app.route_feedback`.

### Job huấn luyện lại (`app/ml/retrain.py`, 02:00 giờ Việt Nam)

Job **không** huấn luyện mỗi đêm. Lượt hợp lệ = `run.rated` của buổi chạy được tính, tuyến chọn nằm trong 5 tuyến đã
hiển thị của một lần gợi ý có ảnh chụp (một lượt mỗi lần gợi ý, lấy lần chấm mới nhất).

1. Ngưỡng (đếm từ lần huấn luyện trước; chưa có thì từ lúc bản đang chạy được kích hoạt): **≥ 100 lượt hợp lệ mới**,
   của **≥ 10 người**, **≥ 7 ngày**. Chưa đủ → `SKIPPED`, dừng. Biến `ROUTE_RANKER_MIN_NEW_FEEDBACK`, `..._MIN_NEW_USERS`,
   `..._MIN_DAYS_SINCE_LAST`.
2. Dữ liệu = khảo sát của nhóm (198 lượt, 20 người, `gain = số sao − 1`) + phản hồi thật. Nhãn phản hồi thật: tuyến
   được chọn `số sao − 1` (chạy chưa xong, `completion_ratio < 0,9`: trừ thêm 1, tối thiểu 0); tuyến hiển thị không
   được chọn `1`. Lượt có tuyến thiếu đặc trưng bắt buộc bị bỏ.
3. Huấn luyện `ranking.stage_b.train_hybrid` với tham số khóa (alpha 10, 50 cây, `HYBRID_PARAMS`); trước đó kiểm tra
   `stage_b.py`, `preprocess.py`, `metrics.py`, `fuzzy/engine.py` đúng mã băm trong `xgb_lopo_lock.json`.
4. Tập giữ lại theo **người**: người dùng app có băm `user_id` < 30 % (cố định qua mọi lần chạy, không mô hình nào học
   họ). Người khảo sát luôn ở tập huấn luyện vì gói của nhóm đã học họ.
5. Thay mô hình khi NDCG@3 (cách tính của step09) của bản mới **≥ bản đang chạy − 0,02** → `PROMOTED`, nạp ngay;
   không thì `REJECTED`, giữ bản cũ. File mô hình + `deployment.json` (định dạng step10) lưu ở volume `route-models`.

Bảng `route_app.ranker_versions` (BASELINE = gói của nhóm, RETRAINED) và `route_app.ranker_jobs` (kết quả từng lần).

### Thời tiết

OpenWeatherMap `weather` + `air_pollution` gọi song song (timeout 2 giây), cache Redis `route:weather:{lat}:{lon}`
theo ô 0,05°, TTL 900 giây. Không có key hoặc API lỗi → `source = UNAVAILABLE`, `isDark` theo giờ địa phương
(trước 6:00, sau 18:30); gợi ý tuyến vẫn chạy. Key không bao giờ ghi ra log.

### Đo (Docker trên máy dev, 28/11/2026, `v28`, 3,5 giây mỗi thuật toán)

| | Thời gian trả lời | Ghi chú |
|---|---|---|
| LOOP 3 / 5 / 7 km, điểm mặc định | 4,2 / 4,0 / 4,1 s | 5–10 tuyến chọn từ 15–40 ứng viên |
| LOOP 5 km, hai điểm phía đông | 5,0–5,2 s | A2 vượt hạn tới 1,4 s (chỉ kiểm tra hạn giữa các bước beam — mã của nhóm) |
| Các bước sau sinh tuyến | ~0,2–0,4 s | lưu 0,02–0,09 s, v3 0,04–0,15 s, ngữ cảnh 0,02–0,11 s, xếp hạng 0,02–0,06 s |

Mỗi tiến trình mất ~1,1–1,6 s chuẩn bị (đồ thị con 0,4 s, `select_start` của nhóm 0,65–1,15 s) trước khi thuật toán chạy;
v28 luôn dùng hết ngân sách để gom 20 ứng viên (v26 thường dừng sớm khi có 10), nên một lần gợi ý ≈ 4–5 s. Muốn nhanh hơn:
giảm `ROUTE_ALGO_TIME_LIMIT_S` (pool nhỏ hơn) hoặc `ROUTE_GENERATION_POLICY=v27`. Một số điểm ở 7 km không ra tuyến trong
3,5 s (v27 và v28 như nhau) → thử lại A1 dung sai 20 %, tổng ~10 s rồi 8002.

Huấn luyện lại: trên Windows, `stage_b.train_hybrid` với dữ liệu khảo sát cho đúng từng bit mô hình của nhóm; trên Linux
(Docker) ra mô hình khác cùng chất lượng (tương quan thứ hạng > 0,95, NDCG@3 lệch ≤ 0,03) vì bước lấy mẫu cặp của
LambdaRank dùng `std::shuffle` của thư viện C++ (MSVC khác libstdc++). Job luôn so với bản đang chạy trên tập giữ lại.

## API

| # | Method | Đường dẫn | Quyền | Mô tả |
|---|---|---|---|---|
| 1 | POST | `/api/v1/routes/suggestions` | Đăng nhập | Gợi ý 5 tuyến (GeoJSON `FeatureCollection`) |
| 2 | GET | `/api/v1/routes/suggestions/{requestId}` | Chủ yêu cầu | Trả lại đúng kết quả API 1 |
| 3 | GET | `/api/v1/routes/{routeId}` | Đăng nhập | Một `Feature` |
| 4 | GET | `/api/v1/routes/weather?latitude&longitude` | Đăng nhập | `WeatherSnapshot` |
| 5 | GET | `/internal/routes/{routeId}` | Token nội bộ | Cho Running khi bắt đầu chạy |
| 6 | POST | `/internal/routes/{routeId}/selections` | Token nội bộ | `{runId, userId}`: ghi nhận tuyến được chọn |
| 7 | GET | `/health` | Công khai | `{"status": "UP"}` |
| 8 | GET | `/api/v1/admin/routes/ranker` | ADMIN | Bản đang triển khai, ngưỡng, số lượt hợp lệ, job gần nhất, `rollbackTo` |
| 9 | POST | `/api/v1/admin/routes/ranker/jobs` | ADMIN | Chạy job ngay (vẫn kiểm tra ngưỡng), 202 `{jobId}` |
| 10 | GET | `/api/v1/admin/routes/ranker/jobs` | ADMIN | Lịch sử job |
| 11 | GET | `/api/v1/admin/routes/ranker/versions` | ADMIN | Lịch sử phiên bản |
| 12 | POST | `/api/v1/admin/routes/ranker/rollback` | ADMIN | Quay về bản trước của bản đang chạy |
| 13 | GET | `/api/v1/admin/routes/statistics?days` | ADMIN | Thống kê gợi ý |

Mọi response: `{code, message, result, errors?, timestamp}` như các service Java. Swagger: `http://localhost:8087/docs`.

| Mã | HTTP | Ý nghĩa |
|---|---|---|
| 1001 / 1002 / 1004 / 1007 / 1999 | 400 / 401 / 404 / 401 / 500 | Validation, chưa đăng nhập, không tìm thấy, token nội bộ sai, lỗi hệ thống |
| 8001 | 422 | Ngoài khu vực có bản đồ (ngoài khung bao, hoặc cách node gần nhất > 500 m) |
| 8002 | 422 | Không tìm được tuyến |
| 8003 | 400 | Mục tiêu không tương ứng 1–30 km |
| 8004 | 409 | Cần cân nặng cho mục tiêu calo |
| 8005 | 404 | Không tìm thấy lần gợi ý |
| 8006 | 404 | Không tìm thấy tuyến |
| 8007 | 409 | Buổi chạy đã ghi nhận tuyến khác |
| 8008 | 503 | Đang bận |
| 8009 | 409 | Đang có job xếp hạng khác chạy |
| 8011 | 409 | Rollback khi bản đang chạy không có bản trước (gói gốc của nhóm) |

## Chạy

1. Đặt `road_network_export.xlsx`, `hanoi_environment_cleaned_v2.csv` (từ `environment_pipeline/processed_v2/`) và
   `MapHaDongosm.pbf` (từ `data/raw/osm/` của RunningRouteSystem) vào `infra/route-data/` (đã có trong `.gitignore`).
   Điền `OPENWEATHER_API_KEY` trong `.env` (có thể để trống).
2. `docker compose up -d --build route-service`: `route-data-init` (cùng image) chạy migration, nạp bản đồ (khoảng
   25 giây, so số dòng từng bảng, lệch thì rollback), rồi nạp ngữ cảnh OSM (kiểm tra sha256 file PBF và PBF khớp bảng
   `roads`, sau đó so số dòng với báo cáo nạp của nhóm) rồi thoát; phần nào đã có thì bỏ qua.
3. Gọi thử bằng Swagger: `http://localhost:8087/docs`.

Chạy ngoài Docker (Python 3.12):

```bash
pip install -r requirements.txt
cp .env.example .env            # DATABASE_URL, REDIS_URL, ...
uvicorn app.main:app --port 8087
pytest                          # test cần DB (@pytest.mark.db) bỏ qua khi không có DATABASE_URL
DATABASE_URL=postgresql://... pytest -m db
```

Chạy test trong image (giống môi trường thật, có DB của docker compose):

```bash
docker compose run --rm --no-deps -v ./backend/route-service/tests:/app/tests -v ./backend/route-service/benchmarks:/app/benchmarks \
  -v ./backend/route-service/pytest.ini:/app/pytest.ini -e KAFKA_ENABLED=false route-service python -m pytest -q
```

Công cụ dòng lệnh của nhóm vẫn dùng được (biến `DB_USER`, `DB_PASSWORD`, `DB_HOST`, `DB_NAME=route_db`):
`python -m gen_road.main --lat 20.9365631 --lon 105.7014037 --distance 5000 --algorithm A1`.
