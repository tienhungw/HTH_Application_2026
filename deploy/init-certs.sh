#!/bin/sh
# Lấy chứng chỉ Let's Encrypt LẦN ĐẦU cho api.$DOMAIN và mqtt.$DOMAIN (certbot --standalone trên cổng 80),
# rồi chép chứng chỉ MQTT cho Mosquitto. Chạy trên VPS, ở thư mục gốc repo, SAU KHI bản ghi DNS đã trỏ về VPS:
#
#   sh deploy/init-certs.sh               # chứng chỉ thật
#   STAGING=1 sh deploy/init-certs.sh     # thử với máy chủ staging của Let's Encrypt (không bị giới hạn số lần,
#                                         # chứng chỉ KHÔNG được tin; xong thì chạy lại không có STAGING)
#
# Nginx bị dừng trong lúc lấy chứng chỉ (certbot cần cổng 80). Các lần gia hạn sau dùng webroot qua Nginx đang chạy:
# xem deploy/renew-certs.sh.
set -eu
cd "$(dirname "$0")/.."

env_value() { [ -f .env ] && sed -n "s/^$1=//p" .env | tail -n 1 | tr -d '\r"' || true; }
DOMAIN="${DOMAIN:-$(env_value DOMAIN)}"
EMAIL="${LETSENCRYPT_EMAIL:-$(env_value LETSENCRYPT_EMAIL)}"
COMPOSE="docker compose -f docker-compose.yml -f docker-compose.prod.yml"

if [ -z "$DOMAIN" ] || [ "$DOMAIN" = "example.com" ]; then
  echo "Đặt DOMAIN=<tên miền thật> trong .env (example.com chỉ dùng để thử cấu hình)" >&2
  exit 1
fi
if [ -z "$EMAIL" ]; then
  echo "Đặt LETSENCRYPT_EMAIL trong .env (Let's Encrypt gửi cảnh báo hết hạn tới địa chỉ này)" >&2
  exit 1
fi

STAGING_FLAG=""
if [ "${STAGING:-0}" = "1" ]; then
  STAGING_FLAG="--staging"
  echo "Dùng máy chủ STAGING của Let's Encrypt."
fi

# Kiểm tra DNS trước để không tốn lượt cấp chứng chỉ khi bản ghi chưa trỏ đúng
for name in api mqtt; do
  if command -v getent >/dev/null 2>&1 && ! getent hosts "$name.$DOMAIN" >/dev/null; then
    echo "Chưa phân giải được $name.$DOMAIN. Tạo bản ghi A trỏ về IP VPS rồi chờ DNS cập nhật." >&2
    exit 1
  fi
done

$COMPOSE stop nginx >/dev/null 2>&1 || true

for name in api mqtt; do
  # Thư mục live/ không do certbot tạo (không có cấu hình renewal) làm certbot sinh tên "-0001": xóa trước
  $COMPOSE run --rm --no-deps -T --entrypoint sh certbot -c "
    if [ -d /etc/letsencrypt/live/$name.$DOMAIN ] && [ ! -f /etc/letsencrypt/renewal/$name.$DOMAIN.conf ]; then
      echo 'Xóa chứng chỉ không phải của certbot (tự ký) cho $name.$DOMAIN'
      rm -rf /etc/letsencrypt/live/$name.$DOMAIN /etc/letsencrypt/archive/$name.$DOMAIN
    fi"
  echo "Lấy chứng chỉ cho $name.$DOMAIN ..."
  $COMPOSE run --rm --no-deps -p 80:80 certbot certonly --standalone --non-interactive --agree-tos \
    --email "$EMAIL" --no-eff-email --key-type ecdsa \
    -d "$name.$DOMAIN" --cert-name "$name.$DOMAIN" $STAGING_FLAG
done

sh deploy/sync-mqtt-certs.sh >/dev/null
echo "Xong. Chạy cả hệ thống: $COMPOSE up -d"
echo "Rồi đặt lịch gia hạn (crontab -e), xem deploy/README.md mục 5."
