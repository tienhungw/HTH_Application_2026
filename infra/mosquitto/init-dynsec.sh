#!/bin/sh
# Tạo file cấu hình Dynamic Security (kèm tài khoản admin) ở lần chạy đầu tiên.
# Muốn khởi tạo lại tài khoản admin: docker volume rm doan2026_mosquitto-data
set -e

CONFIG_FILE=/mosquitto/data/dynamic-security.json

if [ -f "$CONFIG_FILE" ]; then
  echo "Dynamic Security config already exists, skipping init"
  exit 0
fi

if [ -z "$MQTT_ADMIN_USERNAME" ] || [ -z "$MQTT_ADMIN_PASSWORD" ]; then
  echo "MQTT_ADMIN_USERNAME and MQTT_ADMIN_PASSWORD are required" >&2
  exit 1
fi

mosquitto_ctrl dynsec init "$CONFIG_FILE" "$MQTT_ADMIN_USERNAME" "$MQTT_ADMIN_PASSWORD"
# Broker chạy bằng user mosquitto (uid 1883) nên phải đọc/ghi được file này
chown 1883:1883 "$CONFIG_FILE"
echo "Dynamic Security initialised with admin user $MQTT_ADMIN_USERNAME"
