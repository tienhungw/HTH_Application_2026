#!/bin/sh
# Sao lưu mọi database của hệ thống (pg_dump định dạng custom -Fc, mỗi database một file), giữ 7 bản gần nhất.
# Chạy trên máy đang chạy docker compose, từ thư mục bất kỳ:
#
#   sh infra/scripts/backup-db.sh                       # lưu vào /var/backups/doan2026/<ngày-giờ>/
#   BACKUP_DIR=$HOME/backups KEEP=14 sh infra/scripts/backup-db.sh
#
# Cron hằng ngày lúc 3 giờ (crontab -e trên VPS):
#   0 3 * * * cd /opt/doan2026 && sh infra/scripts/backup-db.sh >> /var/log/doan2026-backup.log 2>&1
#
# Khôi phục một database (ví dụ device_db): dừng service dùng nó, rồi
#   docker compose -f docker-compose.yml -f docker-compose.prod.yml stop device-service
#   docker compose -f docker-compose.yml -f docker-compose.prod.yml exec -T postgres \
#     sh -c 'pg_restore -U "$POSTGRES_USER" -d device_db --clean --if-exists --no-owner' < /var/backups/doan2026/<bản>/device_db.dump
#   docker compose -f docker-compose.yml -f docker-compose.prod.yml start device-service
set -eu
cd "$(dirname "$0")/../.."

BACKUP_DIR="${BACKUP_DIR:-/var/backups/doan2026}"
KEEP="${KEEP:-7}"
COMPOSE="${COMPOSE:-docker compose -f docker-compose.yml -f docker-compose.prod.yml}"
STAMP=$(date +%Y-%m-%d_%H%M%S)
TARGET="$BACKUP_DIR/$STAMP"
mkdir -p "$TARGET"
chmod 700 "$BACKUP_DIR" 2>/dev/null || true

# Lấy danh sách database của service (auth_db, user_db, ..., route_db) ngay trong container,
# dùng POSTGRES_USER của container để không phải đọc mật khẩu ở đây
DATABASES=$($COMPOSE exec -T postgres sh -c \
  'psql -U "$POSTGRES_USER" -d postgres -Atc "SELECT datname FROM pg_database WHERE datname LIKE '"'"'%\_db'"'"' ORDER BY 1"' \
  | tr -d '\r')
[ -n "$DATABASES" ] || { echo "Không tìm thấy database nào (postgres có đang chạy?)" >&2; exit 1; }

for db in $DATABASES; do
  echo "[$(date +%H:%M:%S)] pg_dump $db"
  $COMPOSE exec -T postgres sh -c "pg_dump -U \"\$POSTGRES_USER\" -Fc $db" > "$TARGET/$db.dump.part"
  mv "$TARGET/$db.dump.part" "$TARGET/$db.dump"
done
echo "Đã sao lưu vào $TARGET"

# Giữ KEEP thư mục mới nhất (tên theo ngày giờ nên sắp xếp chữ = sắp xếp thời gian)
ls -1d "$BACKUP_DIR"/*/ 2>/dev/null | sort | head -n "-$KEEP" | while read -r old; do
  echo "Xóa bản cũ $old"
  rm -rf "$old"
done
