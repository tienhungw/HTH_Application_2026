# running-service

Buổi chạy (Java Spring Boot, cổng 8086, database `running_db` có PostGIS), 18 API.
- **7B**: máy trạng thái buổi chạy, nhận dữ liệu cảm biến, tính quãng đường/nhịp độ/tốc độ/calo, đẩy realtime qua
  WebSocket, tự kết thúc khi tới đích, lịch sử, API nội bộ.
- **7C**: cảnh báo nhịp tim, SOS, đánh giá, thống kê, trang chủ, admin.

## Nguyên tắc

- **Nguồn GPS duy nhất là thiết bị IoT**: Thiết bị → Device Service → Kafka `device.telemetry-received`
  (key = `userId`) → Running. App không gửi vị trí, không hỏi vị trí liên tục.
- **Backend tính và quyết định**, app chỉ vẽ bản đồ, hiển thị số, hiện popup từ dữ liệu được đẩy về.
- **PostgreSQL là nguồn chính** của kết quả (`runs`, quãng đường cập nhật mỗi điểm) và điểm mốc; **Redis** giữ trạng
  thái đang chạy để không đọc database mỗi 2 giây (`running:active|live|window|last-push:*`) và đủ điểm GPS của buổi
  đang chạy (`running:points:*`, xem "Lưu điểm GPS"). Mất Redis thì dựng lại từ `runs`, 30 điểm mốc cuối và số lần
  tạm dừng.
- **Trạng thái Redis đọc và ghi trong cùng khóa dòng `runs`** (`LockedRedisWrite`): ghi ngay trong transaction, không
  đợi sau commit (lúc đó khóa đã nhả, luồng khác có thể đọc trạng thái cũ rồi ghi đè). Rollback thì xóa key, lần sau
  dựng lại từ database. Mỗi lần ghi là một khối MULTI/EXEC. Chỉ lệnh không phụ thuộc trạng thái cũ (xóa key khi kết
  thúc, sorted set hạn cảnh báo, WebSocket, Kafka) chạy sau commit.
- Mỗi người tối đa một buổi `RUNNING`/`PAUSED` (unique index `ux_runs_one_active`).

## Máy trạng thái

`RUNNING ⇄ PAUSED → FINISHED`, hoặc `RUNNING/PAUSED → DISCARDED` (hủy, không có trong lịch sử).
Thời gian chạy tính bằng đồng hồ server: cộng dồn các khoảng `RUNNING` (`active_duration_ms` + đoạn đang mở).
Bản tin cảm biến, lệnh `PATCH /api/v1/runs/current` (tạm dừng/tiếp tục/kết thúc/hủy) và job đều **khóa dòng** buổi chạy (`PESSIMISTIC_WRITE`).

## Xử lý một bản tin cảm biến

| Trường hợp | Kết quả điểm | Quãng đường |
|---|---|---|
| Không phải thiết bị của buổi chạy | bỏ qua | — |
| Không có GPS | `NO_GPS` (nhịp tim vẫn ghi) | không cộng |
| Đang tạm dừng | `PAUSED`, cập nhật vị trí hiển thị | không cộng |
| Điểm đầu của đoạn (mới bắt đầu / vừa tiếp tục) | mốc, `accepted` | 0 |
| Cách mốc > 60 giây (mất tín hiệu) | mốc mới, `GAP_ANCHOR` | 0 |
| Tốc độ đoạn > 30 km/h | `JUMP`, **giữ mốc cũ** | không cộng |
| Cách mốc < 2 m | `NOISE`, giữ mốc | không cộng |
| Còn lại | `accepted` | `+haversine`, calo `+= MET(tốc độ) × cân nặng × giờ` |

MET dùng `common-lib/Utils/RunningMet` (giống hệt `route-service/app/core/met.py`). Sau mỗi bản tin: kiểm tra
**tới đích** — cách đích ≤ 10 m và đã chạy ≥ 95 %, hoặc ≤ 25 m và ≥ 100 % (điều kiện quãng đường bắt buộc vì
tuyến vòng có điểm xuất phát là đích) → kết thúc `AUTO_ARRIVED`. Sau commit: ghi Redis, đẩy `run-live` nếu đã
qua 5 giây kể từ lần đẩy trước (`SET running:last-push:{runId} NX PX 5000`).

## Thiết bị dùng chung (phiên sử dụng)

Một thiết bị ghép tối đa 3 tài khoản; tại một thời điểm chỉ **một** người dùng thiết bị cho một buổi chạy.

- **Bắt đầu chạy** kiểm tra theo thứ tự: 7003 đang có buổi chạy → 7005 chưa ghép thiết bị → 7006 thiết bị không ONLINE
  → **7014 thiết bị đang được tài khoản khác giữ** → 7007 thiếu cân nặng → 7008 tuyến không dùng được. Qua hết mới
  gọi `POST /internal/devices/{deviceId}/sessions` (nguyên tử ở Device Service: hai tài khoản bắt đầu cùng lúc thì
  người sau nhận 7014), rồi lưu buổi chạy; lưu thất bại thì trả thiết bị ngay.
- **Trả thiết bị** sau commit khi buổi chạy kết thúc theo mọi cách (`FINISHED`: tay, tới đích, `AUTO_ABANDONED`,
  `ACCOUNT_DELETED`; và `DISCARDED`): `DELETE /internal/devices/{deviceId}/sessions/{runId}`, chạy nền, thử lại
  2s/4s/8s/16s (`app.running.device-release-*`). Hết lượt thì Device Service tự trả sau 3 giờ không có bản tin.
- `device.telemetry-received` chỉ phát cho người đang giữ thiết bị (`userId` = người đó, vẫn là key Kafka), nên luồng
  xử lý bản tin không đổi.

## Kết thúc (tay, tới đích, bỏ dở, xóa tài khoản)

`track_geom` = các điểm được chấp nhận theo thời gian (từ bộ đệm đủ điểm, xem "Lưu điểm GPS"), đơn giản hóa 3 m;
`run_splits` mỗi km (nội suy thời điểm chạm mốc, không tính
thời gian tạm dừng và mất tín hiệu); `completion_ratio`; `counted` = ≥ 100 m và ≥ 60 giây. `counted` → phát
`run.completed` (key `userId`, `durationSeconds` = thời gian chạy thật) cho Club (bảng xếp hạng sự kiện) và User
(`totalDistance`). Sau commit: xóa key Redis, đẩy `RUN_FINISHED` kèm `RunSummaryResponse`.

Job mỗi phút: tạm dừng quá 2 giờ, hoặc đang chạy mà 30 phút không có dữ liệu → `AUTO_ABANDONED`.
`auth.user-deleted`: kết thúc `ACCOUNT_DELETED` (không phát `run.completed`) rồi xóa mọi buổi chạy và điểm GPS.
`device.status-changed`: cập nhật `deviceConnected`, đẩy `DEVICE_DISCONNECTED`/`DEVICE_RECONNECTED`, không tự tạm dừng.

## Lưu điểm GPS

Thiết bị gửi 1 điểm mỗi 2 giây (≈ 1 800 điểm mỗi giờ chạy). Mọi điểm vẫn được tính quãng đường, nhịp độ, calo, cảnh báo
nhịp tim, luật chống gian lận như trước; chỉ việc điểm nào được **ghi xuống database** thay đổi.

```
thiết bị ─▶ RunTelemetryServiceImpl ─┬─▶ Redis running:points:{runId}  (mọi điểm, RPUSH sau commit, TTL live-ttl)
                                     ├─▶ run_track_points             (chỉ điểm mốc: KeyframePolicy)
                                     └─▶ runs                         (quãng đường, points_received / with_gps / jump)
kết thúc ─▶ đọc bộ đệm: đủ (= points_received) → FULL, thiếu → điểm mốc (KEYFRAMES); runs.track_source
          ─▶ track_geom (JTS, đơn giản hóa 3 m) · run_splits · cờ gian lận · run_heart_rate_series (15 giây)
          ─▶ xóa bộ đệm
mỗi đêm 03:15 (TrackPointRetentionJob) ─▶ xóa run_track_points của buổi đã kết thúc > 30 ngày khi đã có tóm tắt
```

**Điểm mốc** (`KeyframePolicy`, lưu khi thỏa một điều kiện): điểm mốc đầu đoạn (bắt đầu, tiếp tục, `GAP_ANCHOR`); qua
10 giây hoặc 20 m kể từ điểm mốc trước; đổi hướng > 30° (khi đã cách ≥ 8 m); nhịp tim đổi ≥ 10 bpm hoặc ≥ ngưỡng cảnh
báo. **Luôn lưu:** điểm bị loại (`JUMP`, `NOISE`, `NO_GPS`), điểm tạm dừng có tọa độ đầu tiên của mỗi lần dừng, điểm
trong khoảng đang nghi gian lận, điểm khi đang có cảnh báo nhịp tim, điểm cuối trước khi kết thúc. Thông tin điểm mốc
trước nằm trong `LiveRunState` (Redis, ghi trong khóa); mất Redis thì dựng lại từ điểm mốc cuối trong database — cửa sổ
nhịp độ khi đó thưa hơn (chấp nhận được, chỉ ảnh hưởng nhịp độ hiện tại tới khi đủ điểm mới).

**Bộ đệm Redis** ghi sau commit (khác trạng thái ở mục Nguyên tắc): danh sách chỉ nối thêm, không đọc–sửa–ghi; điểm
của một buổi xử lý tuần tự (Kafka key = userId + khóa dòng `runs`). Điểm đang chờ commit vẫn đọc được trong cùng
transaction (điểm làm buổi chạy tự tới đích). Ghi lỗi → bộ đệm thiếu → kết thúc dùng điểm mốc (`KEYFRAMES`, log WARN).
`FREQUENT_JUMPS` dùng bộ đếm `points_with_gps` / `points_jump` nên cùng kết luận với cả hai nguồn.

**Đọc:** `GET /runs/current` vẽ từ bộ đệm (thiếu thì điểm mốc). Biểu đồ nhịp tim (`GET /runs/{runId}/heart-rate`)
đọc `run_heart_rate_series` — **độ mịn còn 15 giây** (trung bình mỗi 15 giây); trung bình / tối đa vẫn tính trên mọi mẫu.
Buổi cũ chưa có chuỗi thì đọc điểm như trước (job dọn tự dựng chuỗi trước khi xóa). JSON API không đổi. Chi tiết, xem xét
gian lận (admin, leader CLB) dùng `track_geom` và bảng cờ như trước.

**Dọn:** buổi `FINISHED` quá `retention` (30 ngày) khi đã có `track_geom` (hoặc < 2 điểm) và chuỗi nhịp tim (hoặc không
có mẫu); `SUSPECTED` giữ tới khi được xem xét, tối đa 180 ngày; `CONFIRMED_CHEAT` 180 ngày; `DISCARDED` sau 30 ngày (không
trang nào đọc). Xóa theo lô 5 000 dòng, mỗi lô một transaction; khóa Redis `running:track-retention-lock` (SET NX PX) để
chỉ một instance chạy.

| Cấu hình `app.running.track.*` | Mặc định | Env |
|---|---|---|
| `keyframe.min-interval` | `PT10S` | |
| `keyframe.min-distance-m` | `20` | |
| `keyframe.min-heading-change-deg` / `heading-min-distance-m` | `30` / `8` | |
| `keyframe.min-heart-rate-change` | `10` | |
| `simplify-tolerance-m` | `3` | |
| `heart-rate-series-interval` | `PT15S` | |
| `retention` | `P30D` | `TRACK_RETENTION` |
| `retention-cron` (giờ Việt Nam) | `0 15 3 * * *` | `TRACK_RETENTION_CRON` |
| `retention-enabled` | `true` | `TRACK_RETENTION_ENABLED` |
| `retention-suspected` / `retention-confirmed-cheat` | `P180D` / `P180D` | |
| `retention-batch-size` / `retention-run-batch` | `5000` / `200` | |

**Dung lượng** (đo trên PostgreSQL: dòng `run_track_points` trung bình 151 byte, kèm 2 chỉ mục ≈ 250 byte):

| | Trước | Sau |
|---|---|---|
| 1 giờ chạy đều 10 km/h | 1 801 dòng ≈ 450 KB, giữ mãi | 501 dòng ≈ 125 KB trong 30 ngày, rồi 0 |
| 1 giờ đổi hướng liên tục, nhịp tim dao động mạnh | 1 801 dòng | 652 dòng |
| Docker, chạy giả lập ~18 phút (nhịp tim ngẫu nhiên mỗi điểm nên luật ±10 bpm lưu nhiều) | 538 dòng | 300 dòng |
| Bản tóm tắt giữ lâu dài | `track_geom` đủ điểm | `track_geom` đã đơn giản hóa + chuỗi nhịp tim ≈ 3–4 KB/giờ (240 mẫu) |
| Redis lúc đang chạy | — | ≈ 1 800 phần tử × ~100 byte ≈ 180 KB mỗi giờ chạy, xóa khi kết thúc |

## Cảnh báo gian lận đường chạy (chỉ gắn cờ)

**Không** đổi cách tính quãng đường, calo, thành tích: bộ lọc `JUMP > 30 km/h` và `NOISE < 2 m` giữ nguyên. Buổi bị gắn
cờ **vẫn** phát `run.completed`, vẫn vào bảng xếp hạng CLB và thống kê. Chỉ CONFIRMED_CHEAT (admin kết luận) mới bị loại.
Các tín hiệu là nghi ngờ, không phải kết luận.

| Mã lý do | Khi nào | Luật (ngưỡng mặc định, `app.running.integrity.*`) |
|---|---|---|
| `IMPOSSIBLE_TRAVEL` | Device Service phát `device.location-anomaly` | > 1 km và > 200 km/h so với vị trí hợp lệ gần nhất, xác nhận bằng 2 bản tin liên tiếp (`app.device.integrity.*`) |
| `SUSTAINED_HIGH_SPEED` | Mỗi điểm được chấp nhận | Tốc độ trung bình trượt 60 giây > 20 km/h liên tục ≥ 60 giây |
| `SPEED_HEART_RATE_MISMATCH` | Mỗi điểm được chấp nhận | Trong 60 giây: tốc độ > 14 km/h và nhịp tim TB < min(100, 50 % × (220 − tuổi)), cần ≥ 20 mẫu nhịp tim; không có nhịp tim thì bỏ qua |
| `FREQUENT_JUMPS` | Lúc kết thúc | Điểm bị loại `JUMP` > 10 % số điểm có GPS và ≥ 10 điểm |
| `UNREALISTIC_PACE` | Lúc kết thúc | Nhịp độ TB nhanh hơn 2:50/km (170 s/km) với quãng đường ≥ 1 km |

- Cửa sổ 60 giây (điểm, nhịp tim, khoảng đang mở, lần cảnh báo cuối) ở Redis `running:integrity:{runId}`, không đọc
  database mỗi bản tin. Mỗi khoảng nghi ngờ một dòng `run_integrity_flags`; khoảng liên tiếp cùng lý do gộp một dòng.
- `runs`: `integrity_status` (`CLEAN` | `SUSPECTED` | `CLEARED` | `CONFIRMED_CHEAT`), `integrity_reasons`,
  `suspected_distance_m` (tổng quãng đường trong các khoảng, chặn bởi tổng), `suspected_ratio`, `reviewed_by/at`,
  `review_note`.
- Realtime `INTEGRITY_WARNING` trên `/user/queue/run-events` (`reason`, `speedKmh`, `heartRate`, `at`, `message` đã
  dịch), mỗi lý do tối đa 1 lần / 5 phút. `LiveRunUpdate.integrityStatus` để mở lại app vẫn thấy.
- Kết thúc: `RunSummaryResponse`, chi tiết, lịch sử có `integrityStatus` + `integrityReasons`; `run.completed` thêm
  `integrityStatus`, `suspectedRatio`, `integrityReasons`; buổi `SUSPECTED` phát `run.integrity-flagged`.
  `IMPOSSIBLE_TRAVEL` đến sau khi đã kết thúc vẫn gắn cờ và phát `run.integrity-flagged`.
- Admin kết luận (`PATCH /api/v1/admin/runs/{runId}/integrity`): phát `run.integrity-reviewed`
  (`previousStatus` → `newStatus`, không phát nếu kết luận không đổi). CONFIRMED_CHEAT: Club loại khỏi mọi bảng xếp
  hạng, User trừ `totalDistance`, thống kê cá nhân/trang chủ/hồ sơ nhịp độ của Running không tính; CLEARED: bỏ cờ.

| Event | Hướng | Payload |
|---|---|---|
| `device.location-anomaly` | Device → Running | `deviceId`, `userId`, `runId`, vị trí/thời điểm đầu-cuối, `distanceMeters`, `speedKmh` |
| `run.integrity-flagged` | Running → Club | `runId`, `userId`, `reasons`, `suspectedRatio`, `suspectedDistanceMeters`, `distanceMeters`, `counted` |
| `run.integrity-reviewed` | Running → Club, User, Social | `runId`, `userId`, `previousStatus`, `newStatus`, `counted`, `distanceMeters`, `reasons`, `reviewedBy`, `note` |
| `auth.session-replaced` | Auth → Running | Đóng WebSocket của phiên cũ (khung ERROR `SESSION_REPLACED`); buổi chạy và phiên giữ thiết bị **không** dừng |

## Cảnh báo nhịp tim (7C)

Ngưỡng chốt lúc bắt đầu chạy: `round(0.90 × (220 − tuổi))`, có bệnh tim (mã `HEART`) thì `0.80`, không có tuổi thì
170, cắt về [100, 220]. **Backend quyết định mọi thứ**; app chỉ rung 10 giây, hiện nút "Tắt", gọi API 8.

```
MONITORING ── vượt ngưỡng liên tục ≥ 20 s (mất mẫu > 6 s thì đếm lại) ──▶ ALERTING (hạn 10 s)
ALERTING   ── bấm "Tắt" (≤ hạn + 3 s trễ mạng) ──▶ MUTED 2 phút, misses = 0
ALERTING   ── quá hạn (job mỗi giây) ──▶ misses + 1 ──▶ < 5: COOLDOWN 1 phút │ = 5: SOS tự động → SOS_SENT
MUTED / COOLDOWN ── hết hạn ──▶ MONITORING (phải vượt ngưỡng lại đủ 20 s)
```

- Theo dõi cả lúc `PAUSED` (người chạy có thể dừng vì mệt). Thời gian theo giờ thiết bị (`recordedAt`).
- Trạng thái ở Redis `running:hr:{runId}`, hạn ở sorted set `running:hr-deadlines`; job `ZREM` trước rồi mới xử lý
  (hai tiến trình quét cùng lúc chỉ một bên xử lý). Job phụ mỗi 30 giây quét database phòng mất Redis; mất hash
  trạng thái thì dựng lại từ `run_heart_rate_alerts` và `sos_requests`.
- Lưới an toàn: mẫu nhịp tim thấy `ALERTING` đã quá `deadline + ack-grace + stale-alert-margin` (mặc định 2 giây) thì
  đối chiếu database: cảnh báo còn mở → đưa lại hạn cho job; đã đóng → dựng lại trạng thái từ database (log WARN
  "stuck in ALERTING").
- Mọi thay đổi chạy trong transaction có khóa dòng buổi chạy; đóng cảnh báo bằng `UPDATE ... WHERE outcome IS NULL`;
  unique index `ux_hr_alerts_open` chặn hai cảnh báo mở cùng lúc.
- Mở cảnh báo: đẩy `HEART_RATE_ALERT_STARTED` (`alertId`, `heartRate`, `threshold`, `attempt`, `maxAttempts`,
  `vibrateSeconds`, `deadline`) và phát `health.alert-raised` (Social gửi push khi app chạy nền).
- `LiveRunUpdate` có `heartRateThreshold`, `heartRateAlert`, `alertPhase`, `consecutiveMisses`: mở lại app giữa lúc
  cảnh báo vẫn hiện đúng nút.

## SOS, đánh giá, thống kê (7C)

- **SOS** (bấm tay hoặc tự động): chống bấm trùng 60 giây (`SET running:sos-lock:{userId} NX PX`); vị trí thiết bị nếu
  đang chạy và có vị trí trong 2 phút, không thì vị trí điện thoại gửi kèm, không có thì `NONE`. Lưu `sos_requests`,
  phát `sos.triggered`; Social nhắn SMS kèm link Google Maps và báo bạn bè. Không tự dừng buổi chạy. "Tôi đã an toàn":
  `POST /api/v1/sos/alerts/{sosId}/resolve` của Social.
- **Đánh giá**: buổi `FINISHED` của mình, tạo/sửa trong 24 giờ sau khi kết thúc; mỗi lần lưu phát `run.rated`
  (cả buổi `counted = false`).
- **Trang chủ / thống kê**: chỉ buổi `counted`. Ô theo ngày (`WEEK`, `MONTH`) hoặc tháng (`YEAR`, `ALL`) theo giờ
  Việt Nam, đủ cả ô trống; một truy vấn `date_trunc(... AT TIME ZONE 'Asia/Ho_Chi_Minh')` cho cả biểu đồ lẫn tổng.

## Realtime (WebSocket STOMP)

`ws://localhost:8080/ws/running` qua gateway (WebSocket thuần, không SockJS). Khung `CONNECT` gửi
`Authorization: Bearer <access token>`. Chỉ được `SUBSCRIBE` `/user/queue/**`.

| Kênh | Nội dung |
|---|---|
| `/user/queue/run-live` | `LiveRunUpdate` mỗi 5 giây: vị trí, quãng đường, thời gian, tốc độ/nhịp độ trung bình và hiện tại (30 giây), calo, nhịp tim, còn lại, tiến độ, cách đích, thiết bị còn kết nối |
| `/user/queue/run-events` | `RunEvent`: `STATUS_CHANGED`, `RUN_FINISHED` (data = tóm tắt), `DEVICE_DISCONNECTED`, `DEVICE_RECONNECTED`, `HEART_RATE_ALERT_STARTED`, `HEART_RATE_ALERT_ENDED` (`outcome`, `misses`, `mutedUntil`/`cooldownUntil`), `SOS_SENT`, `INTEGRITY_WARNING` |

Tài khoản đăng nhập ở nơi khác: khung `CONNECT` bằng token phiên cũ bị từ chối, kết nối đang mở nhận khung `ERROR`
(header `message` = `SESSION_REPLACED`) rồi bị đóng (mã 4001). Buổi chạy vẫn tiếp tục: đăng nhập lại, gọi API 2 và
kết nối lại để tiếp tục nhận realtime.

Không gửi cả đường đã chạy mỗi lần: app tự nối vệt từ các bản cập nhật; mở lại app thì gọi API 2.

## Cấu trúc gói

Theo [`CONVENTIONS.md`](../CONVENTIONS.md).

| Gói | Nội dung |
|---|---|
| `Controller` | `RunController` (ghi: bắt đầu, `PATCH /current`, cảnh báo nhịp tim, SOS, đánh giá), `RunQueryController` (đọc: lịch sử, chi tiết, nhịp tim, trang chủ, thống kê), `AdminRunController`, `InternalRunController` |
| `Service` | 6 interface nghiệp vụ: `RunSessionService` (vòng đời buổi chạy: bắt đầu, lệnh, kết thúc do hệ thống, xóa dữ liệu người dùng), `RunTelemetryService` (xử lý bản tin cảm biến), `RunSafetyService` (cảnh báo nhịp tim + SOS), `RunQueryService` (mọi phần đọc của người dùng, admin, nội bộ), `RunRatingService`, `RunIntegrityService` (chống gian lận); trạng thái Redis `LiveRunStore`, `HeartRateStateStore`; bộ đệm đủ điểm `TrackBuffer` (`TrackSample`); `RunRealtimePublisher` |
| `Service/Impl` | 6 `*ServiceImpl` (mỗi lớp ≤ 400 dòng) và lớp phụ trợ package-private: `RunIntegrityMonitor` (phát hiện gian lận, chỉ `RunIntegrityServiceImpl` gọi), `IntegrityRules`, `IntegrityState`, `NewTransactionRunner`, `KeyframePolicy` (điểm nào lưu vào database) |
| `Client` | `DeviceClient`, `RouteClient`, `UserClient`, `DeviceSessionReleaser` (trả thiết bị nền, thử lại) |
| `Event` | Kafka listener: `TelemetryListener`, `LocationAnomalyListener`, `UserDeletedListener`, `SessionReplacedListener` |
| `Job` | `RunWatchdogJob` (bỏ dở), `HeartRateDeadlineJob` (hạn cảnh báo nhịp tim), `TrackPointRetentionJob` (dọn điểm chi tiết) |
| `Mapper` | `RunMapper`, `RunRatingMapper` |
| `Dto/Request`, `Dto/Response` | DTO HTTP (`RunActionRequest` cho `PATCH /current`) |
| `Dto/Realtime` | JSON đẩy qua WebSocket: `LiveRunUpdate` (cũng nằm trong `RunSessionResponse`), `RunEvent`, `HeartRateAlertInfo` |
| `Entity`, `Repository`, `Enums`, `Utils`, `Validator`, `Configuration`, `Exception` | Như tên |

## API

| # | Method | Đường dẫn | Mô tả |
|---|---|---|---|
| 1 | POST | `/api/v1/runs` | Bắt đầu chạy theo `routeId` (201). Kiểm tra trước transaction: đang có buổi → 7003, chưa ghép thiết bị → 7005, thiết bị không ONLINE → 7006, thiết bị dùng chung đang được tài khoản khác dùng → 7014, thiếu cân nặng → 7007, tuyến không có → 7008; rồi giữ thiết bị (7014 nếu người khác vừa giữ) |
| 2 | GET | `/api/v1/runs/current` | Buổi đang chạy: tuyến, số liệu, đường đã chạy (tối đa 2 000 điểm) |
| 3 | PATCH | `/api/v1/runs/current` | Lệnh trên buổi đang chạy, body `{"action": ...}`: `PAUSE` tạm dừng, `RESUME` tiếp tục (hai lệnh trả `RunSessionResponse`), `FINISH` kết thúc, `DISCARD` hủy (hai lệnh trả `RunSummaryResponse`). Thiếu `action` → 400/1001, giá trị lạ → 400/1008; không có buổi → 7002, sai trạng thái → 7004. Thay 4 API `POST /current/{pause,resume,finish,discard}` (xem `API_CHANGES.md`) |
| 4 | GET | `/api/v1/runs?from&to&page&size` | Lịch sử (buổi đã kết thúc, mới nhất trước) |
| 5 | GET | `/api/v1/runs/{runId}` | Chi tiết: GeoJSON tuyến và đường đã chạy, thời gian từng km, dòng thời gian trạng thái |
| 6 | GET | `/internal/runs/{runId}/share-summary?requesterId=` | Cho Social chia sẻ trong chat; polyline Google, quá 5 000 ký tự thì rút gọn Douglas–Peucker (không cắt chuỗi) |
| 7 | GET | `/internal/runs/users/{userId}/pace-profile` | Cho Route: tốc độ trung bình theo thời gian của tối đa 10 buổi tính thành tích ≥ 1 km |
| 8 | POST | `/api/v1/runs/current/heart-rate-alerts/{alertId}/acknowledge` | Tắt cảnh báo nhịp tim: tạm ngừng 2 phút, bộ đếm về 0 |
| 9 | POST | `/api/v1/runs/sos` | Gửi SOS (201; bấm lại trong 60 giây → 200, `duplicate = true`) |
| 10 | PUT | `/api/v1/runs/{runId}/rating` | Đánh giá buổi chạy (1–5 sao, tối đa 5 nhãn, nhận xét) |
| 11 | GET | `/api/v1/runs/{runId}/heart-rate` | Biểu đồ nhịp tim (tối đa 600 điểm) và các lần cảnh báo |
| 12 | GET | `/api/v1/runs/home` | Trang chủ: tổng, tuần này, lần chạy gần nhất kèm bản đồ nhỏ |
| 13 | GET | `/api/v1/runs/statistics?period&date` | Thống kê `WEEK`/`MONTH`/`YEAR`/`ALL` |
| 14 | GET | `/api/v1/admin/runs/statistics` | Admin: thống kê toàn hệ thống, thêm số buổi bị gắn cờ theo lý do trong 30 ngày |
| 15 | GET | `/api/v1/admin/runs/flagged?status&from&to&reason&page&size` | Admin: buổi bị gắn cờ (mặc định `SUSPECTED`), mới nhất trước |
| 16 | GET | `/api/v1/admin/runs/{runId}` | Admin: đường chạy, các khoảng nghi ngờ (thời gian, tốc độ, nhịp tim), `IMPOSSIBLE_TRAVEL` của thiết bị ±1 giờ |
| 17 | PATCH | `/api/v1/admin/runs/{runId}/integrity` | Admin kết luận `{decision: CLEARED \| CONFIRMED_CHEAT, note}` |
| 18 | GET | `/internal/runs/{runId}/integrity` | Cho Club: đường chạy + khoảng nghi ngờ (Club đã kiểm tra quyền Leader/Collaborator) |

| Mã | HTTP | Ý nghĩa |
|---|---|---|
| 7001 | 404 | Không tìm thấy buổi chạy |
| 7002 | 404 | Không có buổi chạy đang diễn ra |
| 7003 | 409 | Đang có buổi chạy chưa kết thúc |
| 7004 | 409 | Không thể {thao tác} buổi chạy đang ở trạng thái {trạng thái} |
| 7005 | 409 | Chưa kết nối thiết bị |
| 7006 | 409 | Thiết bị mất kết nối |
| 7007 | 409 | Cần cân nặng |
| 7008 | 404 | Không tìm thấy tuyến |
| 7009 | 503 | Không kết nối được service khác |
| 7010 | 409 | Cảnh báo đã kết thúc |
| 7011 | 409 | Chỉ đánh giá được buổi đã kết thúc |
| 7012 | 409 | Quá thời gian sửa đánh giá |
| 7013 | 400 | Khoảng thống kê không hợp lệ |
| 7014 | 409 | Thiết bị đang được tài khoản khác sử dụng |
| 7015 | 409 | Chỉ xem xét được buổi chạy đã kết thúc và từng bị gắn cờ |

Swagger: `http://localhost:8086/swagger-ui.html` (cần override mở cổng).

## Test

`mvn -pl running-service -am test` (từ `backend/`) không cần Docker (PostgreSQL nhúng cho test khóa dòng). Giữ các test của
luồng chính: máy trạng thái (`RunStateMachineTest`), vòng đời buổi chạy (`RunSessionServiceImplTest`), bản tin cảm biến
(`RunTelemetryServiceImplTest`), cảnh báo nhịp tim tới SOS tự động (`RunSafetyServiceImplTest`, `HeartRateAlertRaceTest`),
chống gian lận (`IntegrityRulesTest`).

## Chạy thử

1. `docker compose up -d --build` (running-service chờ device, user, route healthy). Bật chia sẻ buổi chạy trong
   chat: `RUNNING_SERVICE_ENABLED=true` trong `.env` rồi tạo lại social-service.
2. Đăng ký thiết bị ở trang admin, ghép trong app, bật thiết bị, nhập cân nặng.
3. Gợi ý tuyến, bắt đầu chạy; thiết bị gửi bản tin lên MQTT topic `devices/<mã>/telemetry` mỗi 2 giây.
4. Xem realtime ngay trên màn chạy của app (WebSocket `/ws/running`).
5. Thiết bị dùng chung: tài khoản thứ hai ghép cùng mã thiết bị (`POST /api/v1/devices/pair`), bắt đầu chạy khi tài khoản
   đầu đang chạy → 7014; tài khoản đầu kết thúc → tài khoản thứ hai bắt đầu được. Trong lúc đó
   `GET /api/v1/devices/me/latest` của tài khoản không chạy không có tọa độ/nhịp tim.
6. Gian lận: chạy 22 km/h nhịp tim ~110 (SUSTAINED_HIGH_SPEED), 16 km/h nhịp tim ~85 (SPEED_HEART_RATE_MISMATCH), nhảy vị
   trí (IMPOSSIBLE_TRAVEL) thì buổi chạy bị gắn cờ; xem ở admin `GET /api/v1/admin/runs/flagged`.
7. Cảnh báo nhịp tim: người 26 tuổi (ngưỡng 175) giữ 185 bpm ~20 giây thì có cảnh báo; không bấm "Tắt" thì sau 5 lần
   (~8 phút) tự gửi SOS, log Social có `[SMS]` kèm link bản đồ (tài khoản cần liên hệ khẩn cấp bên User).
8. Dọn điểm chi tiết: `TRACK_RETENTION=PT1M TRACK_RETENTION_CRON="0 * * * * *" docker compose up -d running-service`, đợi
   một phút: log `Track point retention: …`, `run_track_points` của buổi đã kết thúc bị xóa, chi tiết và biểu đồ nhịp tim
   vẫn hiển thị. Xong thì `docker compose up -d running-service` để về mặc định.

## Cải tiến sau

- **Gửi bù khi mất mạng** (không làm ở đây): firmware ESP32 lưu tạm điểm khi mất mạng và gửi bù kèm giờ đo thật;
  device-service nhận bản tin gửi bù — để không mất quãng đường khi thiết bị mất kết nối giữa buổi.
