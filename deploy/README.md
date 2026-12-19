# Triển khai thật: VPS + tên miền + TLS

Hướng dẫn cho người chưa từng deploy. Khi đã có VPS và tên miền: điền `.env`, trỏ DNS, rồi làm lần lượt các bước dưới.
Trong tài liệu, `example.com` là tên miền mẫu — thay bằng tên miền thật của nhóm.

Sau khi triển khai:

| Thành phần | Địa chỉ |
|---|---|
| API cho app | `https://api.example.com/api/v1/...` |
| WebSocket | `wss://api.example.com/ws/social/...`, `wss://api.example.com/ws/running/...` |
| MQTT cho thiết bị | `mqtt.example.com:8883` (TLS) |

Chỉ 3 cổng mở ra Internet: **80** (Let's Encrypt và chuyển hướng sang https), **443** (Nginx), **8883** (Mosquitto TLS).
Postgres, Redis, Kafka, Kafka UI, Grafana, Prometheus, Mosquitto 1883 và cổng 8080 của gateway không mở.

Các file liên quan:

| File | Vai trò |
|---|---|
| `docker-compose.prod.yml` | Chồng lên `docker-compose.yml`: gỡ cổng, thêm 443/8883, certbot, cấu hình prod |
| `nginx/templates/prod.conf.template` | Nginx prod: TLS cho `api.${DOMAIN}`, chuyển hướng 80 → 443, HSTS |
| `infra/mosquitto/config-prod/mosquitto.conf` | Mosquitto prod: listener 1883 nội bộ + 8883 TLS |
| `deploy/init-certs.sh` | Lấy chứng chỉ lần đầu |
| `deploy/renew-certs.sh` | Gia hạn (cron), nạp lại Nginx và Mosquitto |
| `deploy/sync-mqtt-certs.sh` | Chép chứng chỉ MQTT cho Mosquitto (các script trên tự gọi) |
| `deploy/letsencrypt-roots.pem` | ISRG Root X1 + X2 (giống firmware) để `mosquitto_sub --cafile` kiểm tra broker |
| `infra/scripts/backup-db.sh` | Sao lưu database |

Trong các lệnh dưới, đặt biến cho gọn (chạy ở thư mục gốc repo):

```bash
DC="docker compose -f docker-compose.yml -f docker-compose.prod.yml"
```

## 1. Thuê VPS

Tối thiểu **8 GB RAM, 4 vCPU, 60 GB SSD, Ubuntu 22.04 hoặc 24.04**, có IPv4 công khai.

Vì sao 8 GB RAM (giới hạn `mem_limit` trong `docker-compose.yml`):

| Thành phần | RAM |
|---|---|
| 7 service Java (api-gateway, auth, user, social, club, device, running), mỗi service 512 MB | ~3,5 GB |
| route-service: nạp đồ thị đường (~65 nghìn node) vào RAM, 3 tiến trình | tới 1,5 GB |
| Kafka (heap 512 MB) + ZooKeeper (heap 256 MB) | ~1 GB |
| PostgreSQL + PostGIS, Redis, Mosquitto, Nginx | ~0,5–1 GB |
| Hệ điều hành, Docker, bộ đệm đĩa | ~1 GB |

Cộng lại khoảng 7–7,5 GB lúc tải cao. VPS 4 GB sẽ bị OOM khi build hoặc khi chạy đủ service. 60 GB đủ cho image Docker
(~10 GB), dữ liệu và 7 bản sao lưu.

## 2. Tên miền và DNS

Ở trang quản lý DNS của nhà cung cấp tên miền, tạo 2 bản ghi **A** trỏ về IP VPS:

| Tên (host) | Loại | Giá trị |
|---|---|---|
| `api` | A | `<IP VPS>` |
| `mqtt` | A | `<IP VPS>` |

Chờ vài phút tới vài giờ, rồi kiểm tra (trên máy bất kỳ):

```bash
nslookup api.example.com
nslookup mqtt.example.com      # cả hai phải trả về IP VPS
```

Nếu dùng Cloudflare: để **DNS only** (mây xám) cho `mqtt` (Cloudflare proxy không chuyển MQTT cổng 8883);
`api` cũng nên để DNS only để certbot lấy chứng chỉ bằng HTTP-01 như hướng dẫn này.

## 3. Cài Docker và tường lửa

SSH vào VPS (`ssh root@<IP VPS>`), rồi:

```bash
apt update && apt -y upgrade
# Docker Engine + Compose plugin theo hướng dẫn chính thức: https://docs.docker.com/engine/install/ubuntu/
curl -fsSL https://get.docker.com | sh
docker compose version          # cần >= 2.24.4 (cú pháp !reset / !override trong docker-compose.prod.yml)

apt -y install git ufw mosquitto-clients
ufw default deny incoming
ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw allow 8883/tcp
ufw enable
```

**Lưu ý quan trọng:** cổng Docker publish ra `0.0.0.0` đi thẳng qua iptables và **không** bị ufw chặn. Vì vậy
`docker-compose.prod.yml` gỡ hẳn các cổng nội bộ (`ports: !reset []`) thay vì trông vào ufw. Đừng thêm `ports:` cho
service nội bộ trên VPS; công cụ quản trị (Grafana, Kafka UI) chỉ bind `127.0.0.1` và xem qua SSH tunnel.

## 4. Lấy mã nguồn và tạo `.env`

```bash
git clone <URL repo> /opt/doan2026
cd /opt/doan2026
cp .env.example .env
# Sinh khóa JWT: bước 2 mục "Chạy lần đầu" trong README.md ở thư mục gốc, dán 2 dòng in ra vào .env
nano .env
```

Điền trong `.env` (sinh chuỗi ngẫu nhiên bằng `openssl rand -base64 32`, khóa hex bằng `openssl rand -hex 64`):

| Biến | Giá trị prod |
|---|---|
| `DOMAIN` | tên miền thật, ví dụ `example.com` (không có `api.`/`mqtt.`) |
| `LETSENCRYPT_EMAIL` | email nhận cảnh báo hết hạn chứng chỉ |
| `API_PUBLIC_URL` | `https://api.<DOMAIN>/api/v1` (để nhóm app và lệnh kiểm tra dùng) |
| `POSTGRES_PASSWORD`, `REDIS_PASSWORD`, `INTERNAL_API_TOKEN`, `OTP_HMAC_SECRET` | chuỗi ngẫu nhiên dài |
| `JWT_PRIVATE_KEY`, `JWT_PUBLIC_KEY` | sinh theo README.md gốc, bước 2 mục "Chạy lần đầu" |
| `DEVICE_CODE_HMAC_SECRET` | `openssl rand -hex 64`; **không đổi** sau khi đã đăng ký thiết bị |
| `MQTT_ADMIN_PASSWORD`, `MQTT_INGEST_PASSWORD` | chuỗi ngẫu nhiên dài |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | tài khoản admin thật, mật khẩu mạnh |
| `MAIL_*`, `CLOUDINARY_*`, `OPENWEATHER_API_KEY`, `PUSH_PROVIDER`, `SMS_*` | như bản dev, dùng tài khoản thật |
| `CORS_ALLOWED_ORIGINS` | origin web thật nếu có (ví dụ `https://admin.example.com`); app điện thoại không cần |
| `GRAFANA_ADMIN_PASSWORD` | bắt buộc nếu bật profile `observability` (Grafana từ chối chạy khi trống hoặc là `admin`) |
| `MQTT_PUBLIC_HOST/PORT/TLS` | không cần sửa: prod tự đặt `mqtt.${DOMAIN}`, `8883`, `true` |

Dữ liệu bản đồ của route-service (`infra/route-data/road_network_export.xlsx`, `hanoi_environment_cleaned_v2.csv`)
không nằm trong git: chép tay lên VPS (`scp`) vào `infra/route-data/` trước khi chạy.

Kiểm tra cấu hình hợp lệ: `$DC config > /dev/null && echo OK`.

## 5. Chứng chỉ TLS và chạy hệ thống

```bash
# (Khuyên dùng) thử với máy chủ staging trước để không chạm giới hạn số lần cấp của Let's Encrypt
STAGING=1 sh deploy/init-certs.sh
# Thành công thì lấy chứng chỉ thật (ghi đè bản staging)
sh deploy/init-certs.sh

# Build và chạy (lần đầu 10-20 phút)
$DC up -d --build
$DC ps          # chờ tất cả healthy, kafka-init và route-data-init "Exited (0)"
```

`init-certs.sh` dừng Nginx, dùng `certbot --standalone` trên cổng 80 lấy 2 chứng chỉ `api.<DOMAIN>` và
`mqtt.<DOMAIN>` (khóa ECDSA), rồi chép chứng chỉ MQTT sang volume riêng cho Mosquitto.

**Gia hạn tự động** (chứng chỉ Let's Encrypt có hạn ngắn, certbot gia hạn khi còn dưới 30 ngày): `crontab -e` thêm

```cron
17 3,15 * * * cd /opt/doan2026 && sh deploy/renew-certs.sh >> /var/log/doan2026-certs.log 2>&1
```

`renew-certs.sh` chạy `certbot renew` qua webroot (`/.well-known/acme-challenge/` do Nginx phục vụ), sau đó
`nginx -s reload`, và nếu chứng chỉ MQTT đổi thì gửi **SIGHUP** cho Mosquitto (theo tài liệu `mosquitto.conf(5)`,
`certfile`/`keyfile` được nạp lại khi nhận SIGHUP). Thử ngay: `$DC run --rm certbot renew --dry-run --webroot -w /var/www/certbot`.

## 6. Kiểm tra

Chạy từ **máy khác** (laptop), không phải trên VPS:

```bash
# API qua HTTPS: phải trả 401 {"code":1002,...} (chưa đăng nhập)
curl -i https://api.example.com/api/v1/users/me

# http chuyển sang https
curl -I http://api.example.com/api/v1/users/me          # 301 Location: https://...

# Chứng chỉ MQTT: xem "Verify return code: 0 (ok)" và CN/SAN = mqtt.example.com
openssl s_client -connect mqtt.example.com:8883 -servername mqtt.example.com -CAfile deploy/letsencrypt-roots.pem </dev/null | head -30

# Nghe mọi bản tin thiết bị bằng tài khoản admin MQTT (MQTT_ADMIN_USERNAME / MQTT_ADMIN_PASSWORD trong .env)
mosquitto_sub -h mqtt.example.com -p 8883 --cafile deploy/letsencrypt-roots.pem \
  -u mqtt-admin -P '<MQTT_ADMIN_PASSWORD>' -t 'devices/#' -v
# hoặc: python iot/tools/mqtt_monitor.py --tls --host mqtt.example.com --password '<MQTT_ADMIN_PASSWORD>'

# Bật thiết bị ESP32 đã cấu hình host mqtt.example.com, cổng 8883, TLS bật, rồi
# GET https://api.example.com/api/v1/admin/devices/{id} phải thấy ONLINE và telemetry mới nhất

# Các cổng nội bộ phải ĐÓNG (timeout hoặc refused)
for p in 1883 3000 5432 6379 8080 8090 9090 29092; do nc -zv -w 3 <IP VPS> $p; done
```

`mosquitto_sub` không có `--cafile` hoặc sai tài khoản phải bị từ chối; thử `-p 1883` từ ngoài phải không kết nối được.

## 7. Sao lưu

```bash
sh infra/scripts/backup-db.sh        # pg_dump -Fc từng database vào /var/backups/doan2026/<ngày-giờ>/, giữ 7 bản
```

Cron hằng ngày (`crontab -e`):

```cron
0 3 * * * cd /opt/doan2026 && sh infra/scripts/backup-db.sh >> /var/log/doan2026-backup.log 2>&1
```

Nên chép thư mục `/var/backups/doan2026` ra ngoài VPS định kỳ (máy nhóm, Google Drive...): VPS hỏng là mất cả bản sao lưu.
Ngoài database, giữ an toàn file `.env` (khóa JWT, `DEVICE_CODE_HMAC_SECRET`) và volume `doan2026_mosquitto-data`
(tài khoản MQTT của thiết bị); mất chúng thì phải đăng ký lại mọi thiết bị.

Khôi phục một database (ví dụ `device_db`):

```bash
$DC stop device-service
$DC exec -T postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d device_db --clean --if-exists --no-owner' \
  < /var/backups/doan2026/<bản>/device_db.dump
$DC start device-service
```

## 8. Cập nhật phiên bản

```bash
cd /opt/doan2026
git pull
$DC build
$DC up -d
$DC ps
```

Flyway tự chạy migration mới khi service khởi động. Trước khi cập nhật lớn nên chạy `backup-db.sh`.

## 9. Cho nhóm làm app

- **Không ghi cứng IP** trong mã nguồn app. Lấy địa chỉ từ cấu hình lúc build, ví dụ biến môi trường của Expo
  (`EXPO_PUBLIC_API_URL`, `EXPO_PUBLIC_WS_URL` trong `.env` của app, đọc bằng `process.env.EXPO_PUBLIC_API_URL`).
- Bản dev / demo LAN: `http://<IP LAN>/api/v1` và `ws://<IP LAN>/ws/...` (IP in ra bởi `infra/scripts/set-lan-ip.ps1`).
- Bản thật: `https://api.<tên-miền>/api/v1` và `wss://api.<tên-miền>/ws/social/...`, `wss://api.<tên-miền>/ws/running/...`.
- Bản thật chỉ có HTTPS: http bị chuyển hướng 301, request POST qua http sẽ hỏng, nên phải dùng đúng `https://`.

## 10. Chuẩn bị thiết bị với tên miền thật

Chi tiết: [`iot/firmware/README.md`](../iot/firmware/README.md) (Quy trình A).

1. Trong `iot/firmware/include/NetworkConfig.h` (chép từ `NetworkConfig.example.h`) đặt
   `MQTT_HOST = "mqtt.<tên-miền>"`, `MQTT_PORT = 8883`, `MQTT_TLS = true`, đổi `SETUP_AP_PASSWORD` và `SETUP_PIN`; nạp
   firmware. Hoặc giữ firmware chung và đặt từng thiết bị qua Serial:
   ```text
   config set mqtt_host mqtt.<tên-miền>
   config set mqtt_port 8883
   config set mqtt_tls on
   ```
2. Admin đăng ký mã thiết bị (`POST https://api.<tên-miền>/api/v1/admin/devices`); response có
   `mqtt.host = mqtt.<tên-miền>`, `mqtt.port = 8883`, `mqtt.tls = true` và mật khẩu.
3. `config set mqtt_pass <mật khẩu>`, `reboot`. Thử với một hotspot có 4G: Serial phải hiện
   `[MQTT] Da ket noi broker mqtt.<tên-miền>:8883 (TLS)`.

## Xử lý sự cố

| Dấu hiệu | Cách xử lý |
|---|---|
| `init-certs.sh`: "Chưa phân giải được ..." | Bản ghi DNS chưa có hoặc chưa lan truyền; kiểm tra `nslookup` |
| certbot báo `Timeout during connect` / `Connection refused` | Cổng 80 bị chặn: `ufw status`, tường lửa của nhà cung cấp VPS (security group) |
| certbot báo `too many certificates` | Chạm giới hạn số lần cấp: chờ, lần sau thử bằng `STAGING=1` trước |
| Nginx khởi động lỗi `cannot load certificate` | Chưa chạy `init-certs.sh`, hoặc `DOMAIN` trong `.env` khác tên miền đã lấy chứng chỉ |
| `$DC config` báo `required variable DOMAIN` | Thêm `DOMAIN=` vào `.env` |
| Mosquitto lỗi `Unable to load server certificate` | Chạy lại `sh deploy/sync-mqtt-certs.sh` rồi `$DC restart mosquitto` |
| Thiết bị báo `[TLS] ... -9984` | `mqtt_host` trên thiết bị phải là `mqtt.<tên-miền>`; kiểm tra chứng chỉ bằng `openssl s_client` (mục 6) |
| Thiết bị báo `[DNS] Khong phan giai duoc` | Bản ghi `mqtt` chưa có; hotspot không có Internet |
| Grafana thoát ngay | Đặt `GRAFANA_ADMIN_PASSWORD` trong `.env` |
| Hết RAM, container bị kill (`docker stats`, `dmesg \| grep -i oom`) | VPS cần 8 GB; build từng service một (`$DC build <tên>`) |
