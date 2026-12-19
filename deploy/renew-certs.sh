#!/bin/sh
# Gia hạn chứng chỉ Let's Encrypt (certbot chỉ gia hạn khi còn dưới 30 ngày), rồi cho Nginx và Mosquitto dùng bản mới.
# Đặt cron chạy 2 lần mỗi ngày trên VPS (deploy/README.md mục 5):
#
#   17 3,15 * * * cd /opt/doan2026 && sh deploy/renew-certs.sh >> /var/log/doan2026-certs.log 2>&1
#
# Cách nạp lại đã chọn:
#   - Nginx: "nginx -s reload" (nạp lại cấu hình và chứng chỉ, không ngắt kết nối đang có).
#   - Mosquitto 2.x: gửi SIGHUP. Tài liệu mosquitto.conf(5) ghi certfile và keyfile "will be reloaded when Mosquitto
#     receives a SIGHUP signal". File được chép sang volume riêng thuộc uid 1883 vì lúc nhận SIGHUP Mosquitto đã hạ
#     quyền. Thiết bị đang kết nối giữ phiên cũ; kết nối mới dùng chứng chỉ mới. Nếu kiểm tra bằng openssl s_client
#     vẫn thấy chứng chỉ cũ thì thay SIGHUP bằng: $COMPOSE restart mosquitto (thiết bị tự kết nối lại sau vài giây).
set -eu
cd "$(dirname "$0")/.."
COMPOSE="docker compose -f docker-compose.yml -f docker-compose.prod.yml"

echo "[$(date -u +%Y-%m-%dT%H:%M:%SZ)] Kiểm tra gia hạn chứng chỉ"
$COMPOSE run --rm --no-deps certbot renew --webroot -w /var/www/certbot --quiet

if [ "$(sh deploy/sync-mqtt-certs.sh | tail -n 1)" = "changed" ]; then
  echo "Chứng chỉ MQTT mới: gửi SIGHUP cho Mosquitto"
  $COMPOSE kill -s SIGHUP mosquitto
fi

$COMPOSE exec -T nginx nginx -s reload
