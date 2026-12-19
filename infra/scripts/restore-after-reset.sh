#!/bin/sh
# Nạp lại những thứ không tự sinh ra được sau khi xóa sạch Docker. Chạy MỘT lần, TRƯỚC "docker compose up -d" đầu tiên:
#   sh infra/scripts/restore-after-reset.sh
#
# Đọc từ backup/du-lieu-train/ (không nằm trong git):
#   route_db.dump          lượt gợi ý, tuyến, phản hồi của người dùng (dữ liệu để huấn luyện lại mô hình xếp hạng)
#   dynamic-security.json  tài khoản MQTT, gồm mật khẩu đang nạp trong thiết bị thật hth-14335c040d5c
# Dừng lại nếu database hoặc broker đã có dữ liệu, không ghi đè.
set -eu
export MSYS_NO_PATHCONV=1   # Git Bash: không đổi đường dẫn trong container
cd "$(dirname "$0")/../.."

SRC="${SRC:-backup/du-lieu-train}"
COMPOSE="${COMPOSE:-docker compose}"
for f in route_db.dump dynamic-security.json; do
  [ -s "$SRC/$f" ] || { echo "Thiếu $SRC/$f" >&2; exit 1; }
done

$COMPOSE up -d --wait postgres
sql() { $COMPOSE exec -T postgres sh -c "psql -X -At -U \"\$POSTGRES_USER\" -d route_db -c \"$1\"" | tr -d '\r'; }

if [ "$(sql "SELECT count(*) FROM pg_namespace WHERE nspname IN ('route_app','road_network')")" != "0" ]; then
  echo "route_db đã có dữ liệu: bỏ qua, không ghi đè"
else
  $COMPOSE exec -T postgres sh -c 'pg_restore -U "$POSTGRES_USER" -d route_db --no-owner --exit-on-error --single-transaction' < "$SRC/route_db.dump"
  echo "Đã nạp route_db"
fi
echo "Phản hồi: $(sql 'SELECT count(*) FROM route_app.route_feedback'), lượt gợi ý: $(sql 'SELECT count(*) FROM route_app.suggestions'), tuyến: $(sql 'SELECT count(*) FROM road_network.generated_routes')"

$COMPOSE run --rm --no-deps -T --entrypoint sh mosquitto-init -c '
  f=/mosquitto/data/dynamic-security.json
  if [ -f "$f" ]; then echo "Broker đã có tài khoản MQTT: bỏ qua, không ghi đè"; exit 0; fi
  cat > "$f" && chown 1883:1883 "$f" && chmod 600 "$f" && echo "Đã nạp tài khoản MQTT"' < "$SRC/dynamic-security.json"
echo "Xong. Chạy tiếp: docker compose up -d"
