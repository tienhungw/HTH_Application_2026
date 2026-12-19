# DoAn2026 — Ứng dụng chạy bộ

Đồ án tốt nghiệp: app chạy bộ trên điện thoại (React Native) có câu lạc bộ, bạn bè, gợi ý lộ trình
và thiết bị IoT đo nhịp tim / GPS. Repo này chứa backend (microservice) và hạ tầng Docker.

## Kiến trúc

App điện thoại → **Nginx (80)** → **api-gateway (8080)** → các service.
Gateway là cửa vào duy nhất: xác thực JWT, rate limit, gắn header `X-User-Id` / `X-User-Role` cho service phía sau.
Các service giao tiếp bất đồng bộ qua **Kafka**, dùng chung một **PostgreSQL** (mỗi service một database) và một **Redis**.

| Service | Ngôn ngữ | Cổng | Database | Trạng thái |
|---|---|---|---|---|
| api-gateway | Java (Spring Cloud Gateway) | 8080 | | Có |
| auth-service | Java Spring Boot | 8081 | `auth_db` | Có |
| user-service | Java Spring Boot | 8082 | `user_db` | Có |
| social-service | Java Spring Boot | 8083 | `social_db` | Có |
| club-service | Java Spring Boot | 8084 | `club_db` | Có |
| device-service | Java Spring Boot | 8085 | `device_db` | Có (MQTT) |
| running-service | Java Spring Boot | 8086 | `running_db` (PostGIS) | Có |
| route-service | Python FastAPI | 8087 | `route_db` (PostGIS) | Có (phần 1/2: gợi ý tuyến, chấm điểm theo luật) |

Hạ tầng: PostgreSQL + PostGIS (5432), Redis (6379), Kafka (29092 cho máy host), Kafka UI (8090),
Mosquitto (1883 ở dev; 8883 TLS ở prod, Dynamic Security), Prometheus (9090) + Grafana (3000) (profile `observability`).

Thư mục `backend/common-lib` là thư viện dùng chung: format `ApiResponse`, mã lỗi, i18n, Kafka, security, validator.

| Thư mục | Nội dung |
|---|---|
| `backend/` | Mã nguồn các service (Maven multi-module + route-service Python) |
| `iot/` | Firmware ESP32 (PlatformIO) và công cụ theo dõi MQTT — xem [`iot/README.md`](iot/README.md) |
| `deploy/` | Triển khai thật lên VPS: chứng chỉ Let's Encrypt, hướng dẫn — xem [`deploy/README.md`](deploy/README.md) |
| `infra/` | Cấu hình hạ tầng (Postgres, Kafka, Mosquitto dev/prod, giám sát) |
| `infra/postgres/seed/seed-data.sql` | Dữ liệu mẫu, tự nạp mỗi lần khởi động — xem [Dữ liệu mẫu](#dữ-liệu-mẫu) |
| `infra/scripts/` | `set-lan-ip` (demo LAN), `backup-db.sh` (sao lưu database) |
| `nginx/` | Nginx dev (`nginx.conf`) và prod (`templates/prod.conf.template`) |
| `docker-compose.yml` / `docker-compose.prod.yml` | Chạy dev / chồng thêm cấu hình triển khai thật |

## Chạy lần đầu

Yêu cầu: Docker Desktop, Git Bash (Windows) hoặc terminal Linux/macOS có `openssl`.

```bash
# 1. Tạo file cấu hình
cp .env.example .env

# 2. Sinh cặp khóa JWT rồi dán 2 dòng in ra vào .env (thay JWT_PRIVATE_KEY= và JWT_PUBLIC_KEY=)
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -outform DER -out jwt.der
echo "JWT_PRIVATE_KEY=$(openssl pkcs8 -topk8 -nocrypt -inform DER -in jwt.der -outform DER | openssl base64 -A)"
echo "JWT_PUBLIC_KEY=$(openssl pkey -inform DER -in jwt.der -pubout -outform DER | openssl base64 -A)"
rm jwt.der

# 3. Sửa các giá trị còn lại trong .env (mật khẩu, INTERNAL_API_TOKEN, OTP_HMAC_SECRET, mail, Cloudinary...)

# 4. Build và chạy
docker compose up -d --build
docker compose ps -a     # chờ tất cả healthy; kafka-init, db-seed, mqtt-seed "Exited (0)"
```

Máy ít RAM (Docker Desktop ~8 GB) có thể bị lỗi `failed to receive status: rpc error ... EOF` khi build
3 service Java cùng lúc. Khi đó build lần lượt rồi mới `up`:

```bash
docker builder prune --filter type=exec.cachemount -f   # xóa cache Maven bị hỏng (nếu có)
for s in auth-service user-service social-service club-service device-service api-gateway; do docker compose build $s; done
docker compose up -d
```

Kiểm tra nhanh:

```bash
curl -i http://localhost/api/v1/users/me      # 401, {"code":1002,...}
```

### Dữ liệu mẫu

Mỗi lần `docker compose up -d`, service `db-seed` chạy [`infra/postgres/seed/seed-data.sql`](infra/postgres/seed/seed-data.sql)
sau khi các service đã tạo bảng. File chỉ thêm dòng còn thiếu, không ghi đè và không nhân đôi. Xem lại kết quả:
`docker compose logs db-seed`.

Mật khẩu chung của tài khoản mẫu là `Vatas@2026`. Tài khoản admin lấy từ `ADMIN_EMAIL` / `ADMIN_PASSWORD` trong `.env`.

| Đăng nhập | Dùng để thử |
|---|---|
| `minhanh@vatas.test` | Leader CLB công khai, 7 buổi chạy, trò chuyện, lời mời, thông báo chưa đọc |
| `duchuy@vatas.test` | Collaborator; Leader của một CLB đang bị tạm khóa |
| `thuha@vatas.test` | Member; dùng chung thiết bị với Minh Anh |
| `quangkhai@vatas.test` | Leader CLB riêng tư, có yêu cầu vào CLB chờ duyệt; giao diện tiếng Anh |
| `ngoclan@vatas.test` | Bệnh nền, cảnh báo nhịp tim, SOS tự động |
| `haidang@vatas.test` | Buổi chạy nghi gian lận và đã kết luận gian lận; SOS bấm tay |
| `phuonglinh@vatas.test` | Các yêu cầu đang chờ (kết bạn, tạo CLB); buổi chạy bỏ dở |
| `baotram@vatas.test` | Tài khoản mới, chưa điền hồ sơ |
| `thanhnam@` / `vanphuc@vatas.test` | Bị khóa / chưa xác thực OTP: không đăng nhập được |

- **Thêm**: thêm dòng vào bảng `VALUES` tương ứng trong file (mỗi bảng có chú thích cột) rồi `docker compose up -d`.
- **Bớt hoặc sửa**: sửa file, rồi làm mới toàn bộ vì dòng đã nạp không bị ghi đè:
  `docker compose down -v && docker compose up -d`. Lệnh này **xóa hết** dữ liệu của dự án trong Docker, kể cả tài khoản
  tự đăng ký và thiết bị thật (phải đăng ký lại); sao lưu trước bằng `infra/scripts/backup-db.sh`.
- **Đổi `DEVICE_CODE_HMAC_SECRET`** (hoặc chạy trên máy dùng `.env` khác): tính lại `device_code_hash` của thiết bị thật và 5 thiết bị mẫu
  theo lệnh ghi ở phần 3 của file, nếu không sẽ không ghép được chúng bằng mã. Các dữ liệu khác không ảnh hưởng.
- **Không có sẵn** lần gợi ý lộ trình nào: bấm gợi ý trong app, hệ thống tự sinh.
- **Không nạp**: xóa hai service `db-seed`, `mqtt-seed` khỏi `docker-compose.yml`. Bản prod đã tắt sẵn.

### Bật thêm profile

```bash
docker compose --profile observability up -d   # thêm Prometheus + Grafana
docker compose --profile mail up -d            # thêm Mailpit: xem mail OTP ở http://localhost:8025
```

Khi dev không cần tài khoản Gmail: trong `.env` đặt `MAIL_HOST=mailpit`, `MAIL_PORT=1025`,
`MAIL_SMTP_AUTH=false`, `MAIL_SMTP_STARTTLS=false` rồi bật profile `mail`.
Xem và gọi thử API bằng Swagger của từng service (mục "Đường dẫn hữu ích").

### Mở cổng service để debug

Mặc định chỉ Gateway (8080) và Nginx (80) mở ra máy host.

```bash
cp docker-compose.override.example.yml docker-compose.override.yml
docker compose up -d     # auth-service: 8081, user-service: 8082, social-service: 8083, club-service: 8084, device-service: 8085
```

## Thiết bị IoT (MQTT)

Mosquitto dùng plugin Dynamic Security: device-service tự tạo tài khoản MQTT riêng cho từng thiết bị khi admin
đăng ký, broker áp dụng ngay không cần khởi động lại. Không có tài khoản ẩn danh.

### Kết nối ESP32 thật

Firmware, phần cứng, quy trình chuẩn bị thiết bị và người dùng, cổng cấu hình Wi-Fi, lệnh Serial: [`iot/README.md`](iot/README.md).
Theo dõi bản tin thiết bị trên broker: `python iot/tools/mqtt_monitor.py`.

## IP và tên miền

Thiết bị và app không ghi cứng địa chỉ máy chủ; có hai chế độ:

- **Demo LAN** (laptop chạy Docker, ESP32 + điện thoại cùng hotspot 2,4 GHz): chạy
  `powershell -ExecutionPolicy Bypass -File infra\scripts\set-lan-ip.ps1` (Linux/macOS: `sh infra/scripts/set-lan-ip.sh`).
  Script tìm IP Wi-Fi của laptop, ghi `MQTT_PUBLIC_HOST` vào `.env`, khởi động lại device-service và in lệnh cho thiết bị
  (`config set mqtt_host <IP>`, cổng 1883, tắt TLS — gõ qua Serial hoặc mục Nâng cao của cổng cấu hình) cùng URL cho app
  (`http://<IP>/api/v1`). IP hotspot đổi thì chạy lại, **không cần nạp lại firmware**.
- **APK cho điện thoại thật** (IP được ghi cứng vào APK lúc build): bắt laptop vào hotspot rồi chạy
  `powershell -ExecutionPolicy Bypass -File infra\scripts\build-apk.ps1` (thêm `-StopDocker` cho đỡ RAM, `-DryRun` để xem trước).
  Script tự lấy IP, gọi `set-lan-ip.ps1`, build chế độ ít RAM, kiểm tra IP nằm trong APK, chép ra `apk\VataS-<ngày>-<IP>.apk`
  và trả `frontend/mobile/.env` về `10.0.2.2` cho máy ảo. Hotspot Android đổi dải IP mỗi lần bật lại → IP đổi thì build lại.
- **Triển khai thật** (VPS + tên miền + TLS): app dùng `https://api.<tên-miền>`, thiết bị dùng `mqtt.<tên-miền>:8883`
  có TLS. Xem [`deploy/README.md`](deploy/README.md).

### Xóa dữ liệu MQTT

Tài khoản admin MQTT chỉ được tạo ở lần chạy đầu tiên (`mosquitto-init`). Đổi `MQTT_ADMIN_PASSWORD` hoặc muốn làm lại từ đầu
(mất toàn bộ tài khoản thiết bị trên broker, phải đăng ký lại thiết bị):

```bash
docker compose stop mosquitto device-service
docker compose rm -f mosquitto mosquitto-init
docker volume rm doan2026_mosquitto-data
docker compose up -d
```

## Bảo mật và chống gian lận

### Thiết bị dùng chung (tối đa 3 tài khoản)

- Một thiết bị IoT ghép tối đa 3 tài khoản (`DEVICE_MAX_PAIRINGS`), mỗi tài khoản vẫn một thiết bị. Ghép vẫn bằng mã
  `hth-<MAC>`; tài khoản thứ 4 nhận **6015 `DEVICE_PAIRING_LIMIT_REACHED`**. Gỡ ghép chỉ gỡ của chính mình.
- Mỗi lúc chỉ một người dùng thiết bị: bắt đầu chạy thì Running giữ thiết bị, kết thúc (mọi cách) thì trả; người khác
  bắt đầu chạy trong lúc đó nhận **7014 "Thiết bị đang được tài khoản khác sử dụng"**. Giữ quá 3 giờ không có dữ liệu
  thì tự trả.
- Riêng tư: chỉ người đang dùng (hoặc vừa kết thúc trong 5 phút) thấy tọa độ/nhịp tim ở `GET /api/v1/devices/me/latest`;
  người khác chỉ thấy online/offline, `gpsReady`, `heartRateReady`, `inUseByAnotherAccount`.

### Một phiên đăng nhập cho mỗi tài khoản

- Tài khoản `USER` chỉ có một phiên (`APP_SESSION_SINGLE_SESSION_ROLES`): đăng nhập ở nơi khác thì access token,
  refresh token và WebSocket của phiên cũ bị từ chối ngay với **401, mã 2023 `SESSION_REPLACED`**. Refresh giữ nguyên
  phiên. `ADMIN` mở được nhiều phiên. Buổi chạy đang diễn ra **không** bị dừng. Admin xem 20 lần đăng nhập gần nhất:
  `GET /api/v1/admin/auth/accounts/{id}/logins`.

### Cảnh báo gian lận đường chạy (chỉ gắn cờ)

- Phát hiện: `IMPOSSIBLE_TRAVEL` (device-service, kể cả ngoài buổi chạy), `SUSTAINED_HIGH_SPEED`,
  `SPEED_HEART_RATE_MISMATCH`, `FREQUENT_JUMPS`, `UNREALISTIC_PACE` (running-service). Ngưỡng ở `app.running.integrity.*`
  và `app.device.integrity.*`, chi tiết trong [running-service/README.md](backend/running-service/README.md).
- Buổi bị gắn cờ (`SUSPECTED`) **vẫn** tính thành tích và bảng xếp hạng. Admin kết luận `CONFIRMED_CHEAT` thì bị loại
  khỏi mọi bảng xếp hạng, tổng quãng đường và thống kê; `CLEARED` thì bỏ cờ. Leader/Collaborator có thể loại buổi chạy
  khỏi sự kiện của CLB mình (không đổi trạng thái toàn hệ thống).

### Cho nhóm làm app

| Tình huống | App làm gì |
|---|---|
| HTTP 401 với `code = 2023` (`SESSION_REPLACED`), hoặc khung STOMP `ERROR` có header `message` chứa `SESSION_REPLACED`, hoặc WebSocket đóng với mã 4001 | Hiện "Tài khoản của bạn vừa được đăng nhập trên một thiết bị khác", xóa token, về màn hình đăng nhập. **Không** gọi `/auth/refresh` (cũng trả 2023). Sau khi đăng nhập lại, đăng ký lại push token |
| HTTP 401 `code = 1002` | Như cũ: thử refresh token, thất bại thì đăng nhập lại |
| Ghép thiết bị nhận `code = 6015` | Hiện message server trả (thiết bị đã đủ 3 tài khoản) |
| Bắt đầu chạy nhận `code = 7014` | "Thiết bị đang được tài khoản khác sử dụng", cho thử lại sau |
| `GET /devices/me`: `inUseByAnotherAccount = true` | Hiện thiết bị đang bận; `pairedAccountCount`/`maxPairings` để hiện "2/3 tài khoản" |
| `/devices/me/latest` có `latitude = null` nhưng `gpsReady = true` | Thiết bị đã có GPS nhưng bạn không phải người đang dùng: hiện "Thiết bị sẵn sàng" thay vì bản đồ |
| `RunEvent` `INTEGRITY_WARNING` trên `/user/queue/run-events` | Hiện `data.message` (đã dịch, lời lẽ lịch sự) dạng banner, không dừng buổi chạy. `LiveRunUpdate.integrityStatus = SUSPECTED` để mở lại app vẫn thấy |
| Tóm tắt/lịch sử có `integrityStatus` | `SUSPECTED`: biểu tượng "đang xem xét"; `CONFIRMED_CHEAT`: "không được tính"; `CLEARED`/`CLEAN`: không hiện gì |
| Bảng xếp hạng: `flagged = true`, `flagReasons` | Biểu tượng cờ nhỏ cạnh tên; người đó vẫn giữ thứ hạng |
| Đăng nhập Google / Facebook | `POST /api/v1/auth/social` `{provider, token}` (Google: ID token; Facebook: access token). `newAccount = true` → màn hình hồ sơ, **hỏi số điện thoại** rồi gọi `PUT /api/v1/auth/phone`. Chi tiết, mã lỗi 2024–2034, cách lấy khóa: [auth-service/README.md](backend/auth-service/README.md) |
| `GET /auth/me`: `hasPassword = false` | Tài khoản tạo từ mạng xã hội: cho "Đặt mật khẩu"; đổi số điện thoại / email / xóa tài khoản gửi `socialProvider` + `socialToken` thay `password` |

## Chạy một service bằng IDE

Hạ tầng chạy bằng Docker, service đang code chạy trong IDE (cấu hình mặc định trong `application.yaml` đã trỏ `localhost`):

```bash
docker compose up -d postgres redis kafka kafka-init kafka-ui
docker compose stop auth-service      # nếu đang chạy bản Docker của service đó
```

Trong IDE, mở thư mục `backend/` (Maven project), chạy `AuthServiceApplication` với các biến môi trường
lấy từ `.env` (`POSTGRES_USER`, `POSTGRES_PASSWORD`, `REDIS_PASSWORD`, `JWT_PRIVATE_KEY`, ...).
Kafka từ máy host dùng `localhost:29092`.

Muốn Gateway trong Docker gọi được service đang chạy trên IDE, đặt thêm cho `api-gateway`
biến `AUTH_SERVICE_URL=http://host.docker.internal:8081` (tương tự `USER_SERVICE_URL`).

Build toàn bộ backend:

```bash
cd backend
mvn -q -DskipTests package
```

Khi chạy `mvn test` trên máy, nên dừng bớt container (`docker compose stop auth-service user-service device-service social-service club-service`)
để Maven và JVM của test không tranh RAM với Docker. Mỗi service Java trong Docker đã được giới hạn `mem_limit: 512m`.

## Đường dẫn hữu ích

| | URL |
|---|---|
| API qua Nginx | http://localhost/api/v1/... |
| API qua Gateway | http://localhost:8080/api/v1/... |
| Swagger auth-service | http://localhost:8081/swagger-ui.html (cần override mở cổng) |
| Swagger user-service | http://localhost:8082/swagger-ui.html (cần override mở cổng) |
| Swagger social-service | http://localhost:8083/swagger-ui.html (cần override mở cổng) |
| Swagger club-service | http://localhost:8084/swagger-ui.html (cần override mở cổng) |
| Swagger device-service | http://localhost:8085/swagger-ui.html (cần override mở cổng) |
| Kafka UI | http://localhost:8090 |
| Grafana | http://localhost:3000 (profile `observability`) |

## Quy ước chính

- Mọi API trả `ApiResponse`: `code` (1000 = thành công), `message` (dịch theo `Accept-Language`, mặc định `vi`), `result`, `errors`, `timestamp`.
- Dải mã lỗi: 1xxx chung, 2xxx Auth, 3xxx User, 4xxx Social, 5xxx Club, 6xxx Device, 7xxx Running.
- Hai kiểu ID: chuỗi `String` / `VARCHAR(36)` (dạng UUID, cho thực thể dùng chung giữa các service: người dùng, CLB, sự kiện, thiết bị, buổi chạy...) và số `Long` / `BIGINT` tự tăng (bảng còn lại). Chi tiết: [`backend/CONVENTIONS.md`](backend/CONVENTIONS.md) mục d. Thời điểm dùng `Instant` (`TIMESTAMPTZ`).
- Schema database do Flyway quản lý (`ddl-auto: validate`).
- Phát event sau khi ghi database bằng `EventPublisher.publishAfterCommit(...)`.
- Transactional Outbox (auth, user, social, club, running): `publishAfterCommit` ghi event vào bảng `outbox_events` trong cùng
  transaction, `OutboxRelay` gửi lên Kafka ngay sau commit và chỉ xóa dòng khi Kafka xác nhận; Kafka lỗi thì tự gửi lại
  (chờ 5 giây, tăng dần tới 1 phút), đúng thứ tự theo key. Event có thể giao trùng, consumer bỏ qua nhờ `processed_events`.
  device-service vẫn gửi thẳng: telemetry nhiều và mất vài điểm không đáng kể. Bật cho service khác: thêm migration tạo
  `outbox_events` (chép của auth-service) và `app.outbox.enabled: true`.
- Không dùng `record` trong code Java.
