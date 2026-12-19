#!/bin/sh
# Chép chứng chỉ mqtt.$DOMAIN từ volume letsencrypt sang volume mosquitto-certs, chủ sở hữu uid 1883 (user mosquitto),
# privkey chỉ chủ đọc được. Mosquitto đọc lại file khi nhận SIGHUP sau khi đã hạ quyền, nên không đọc trực tiếp
# /etc/letsencrypt (privkey ở đó chỉ root đọc được).
#
#   sh deploy/sync-mqtt-certs.sh     # in "changed" nếu chứng chỉ mới khác bản Mosquitto đang dùng, ngược lại "unchanged"
#
# Được gọi từ deploy/init-certs.sh, deploy/renew-certs.sh.
set -eu
cd "$(dirname "$0")/.."

env_value() { [ -f .env ] && sed -n "s/^$1=//p" .env | tail -n 1 | tr -d '\r"' || true; }
DOMAIN="${DOMAIN:-$(env_value DOMAIN)}"
[ -n "$DOMAIN" ] || { echo "Chưa đặt DOMAIN trong .env" >&2; exit 1; }
COMPOSE="docker compose -f docker-compose.yml -f docker-compose.prod.yml"

$COMPOSE run --rm --no-deps -T --entrypoint sh certbot -c '
  set -e
  src=/etc/letsencrypt/live/mqtt.'"$DOMAIN"'
  dst=/mosquitto-certs
  if [ ! -f "$src/fullchain.pem" ] || [ ! -f "$src/privkey.pem" ]; then
    echo "Không thấy chứng chỉ $src (chạy deploy/init-certs.sh trước)" >&2
    exit 1
  fi
  if cmp -s "$src/fullchain.pem" "$dst/fullchain.pem" && cmp -s "$src/privkey.pem" "$dst/privkey.pem"; then
    echo unchanged
    exit 0
  fi
  cp -L "$src/fullchain.pem" "$dst/fullchain.pem.new"
  cp -L "$src/privkey.pem" "$dst/privkey.pem.new"
  chown 1883:1883 "$dst/fullchain.pem.new" "$dst/privkey.pem.new"
  chmod 644 "$dst/fullchain.pem.new"
  chmod 600 "$dst/privkey.pem.new"
  mv -f "$dst/fullchain.pem.new" "$dst/fullchain.pem"
  mv -f "$dst/privkey.pem.new" "$dst/privkey.pem"
  echo changed
'
