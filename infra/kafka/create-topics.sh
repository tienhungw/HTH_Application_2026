#!/usr/bin/env bash
# Tạo toàn bộ topic của hệ thống (khớp với DoAn2026.Common.Constants.KafkaTopics).
# Mỗi topic có thêm <topic>.DLT để chứa message xử lý lỗi.
set -euo pipefail

BROKER="${KAFKA_BOOTSTRAP:-kafka:9092}"

RETENTION_1D=86400000
RETENTION_7D=604800000
RETENTION_14D=1209600000

echo "Waiting for Kafka at ${BROKER}..."
until kafka-topics --bootstrap-server "${BROKER}" --list >/dev/null 2>&1; do
  sleep 2
done
echo "Kafka is reachable. Creating topics..."

create() {
  local name="$1" partitions="$2" retention="$3"
  kafka-topics --bootstrap-server "${BROKER}" \
    --create --if-not-exists \
    --topic "${name}" \
    --partitions "${partitions}" \
    --replication-factor 1 \
    --config retention.ms="${retention}"
}

# create_with_dlt <topic> [partitions] [retention.ms]
create_with_dlt() {
  local name="$1" partitions="${2:-3}" retention="${3:-$RETENTION_7D}"
  create "${name}" "${partitions}" "${retention}"
  create "${name}.DLT" 1 "${RETENTION_14D}"
}

# Auth
create_with_dlt auth.user-registered
create_with_dlt auth.account-status-changed
create_with_dlt auth.contact-changed
create_with_dlt auth.user-deleted
create_with_dlt auth.session-replaced

# User
create_with_dlt user.profile-completed
create_with_dlt user.profile-updated

# Social
create_with_dlt social.friend-request-sent
create_with_dlt social.friend-request-accepted

# Club
create_with_dlt club.request-submitted
create_with_dlt club.request-reviewed
create_with_dlt club.member-invited
create_with_dlt club.event-submitted
create_with_dlt club.event-published
create_with_dlt club.notification-requested

# Device: telemetry lưu lượng lớn nên nhiều partition hơn, chỉ giữ 1 ngày
create_with_dlt device.telemetry-received 6 "${RETENTION_1D}"
create_with_dlt device.status-changed
create_with_dlt device.location-anomaly

# Running
create_with_dlt run.completed
create_with_dlt run.rated
create_with_dlt run.integrity-flagged
create_with_dlt run.integrity-reviewed

# Cảnh báo
create_with_dlt health.alert-raised
create_with_dlt sos.triggered

echo "All topics created:"
kafka-topics --bootstrap-server "${BROKER}" --list
