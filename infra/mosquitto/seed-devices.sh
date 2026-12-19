#!/bin/sh
# Tạo tài khoản MQTT cho thiết bị thật và 5 thiết bị mẫu trong infra/postgres/seed/seed-data.sql (giống device-service làm khi admin
# đăng ký thiết bị). Thiếu bước này thì admin khóa / mở / đổi mật khẩu thiết bị mẫu sẽ báo lỗi "Client not found".
# Chạy mỗi lần "docker compose up -d" (service mqtt-seed); thiết bị đã có tài khoản thì bỏ qua.
# Mật khẩu ngẫu nhiên, không ai biết: muốn dùng thật thì vào trang admin bấm "Cấp lại mật khẩu".
# Thiết bị thật hth-14335c040d5c: infra/scripts/restore-after-reset.sh chép lại tài khoản cũ nên giữ được mật khẩu đã nạp
# trong ESP32. Nếu tài khoản được tạo mới ở đây thì phải "Cấp lại mật khẩu" rồi nhập vào thiết bị.
# Thêm thiết bị mẫu: thêm mã vào DEVICES và thêm dòng ở phần 3 của file SQL.
set -e

DEVICES="hth-14335c040d5c hth-5eed00000001 hth-5eed00000002 hth-5eed00000003 hth-5eed00000004 hth-5eed00000005"
DISABLED="hth-5eed00000005"

ctrl() {
  mosquitto_ctrl -h mosquitto -u "$MQTT_ADMIN_USERNAME" -P "$MQTT_ADMIN_PASSWORD" dynsec "$@" 2>&1
}

CLIENTS=$(ctrl listClients)
for code in $DEVICES; do
  echo "$CLIENTS" | grep -qx "$code" && continue
  ctrl createRole "device-$code" >/dev/null || true
  ctrl addRoleACL "device-$code" publishClientSend "devices/$code/telemetry" allow >/dev/null || true
  ctrl addRoleACL "device-$code" publishClientSend "devices/$code/status" allow >/dev/null || true
  ctrl createClient "$code" -i "$code" -p "$(head -c 24 /dev/urandom | od -An -tx1 | tr -d ' \n')" >/dev/null
  ctrl addClientRole "$code" "device-$code" >/dev/null
  [ "$code" = "$DISABLED" ] && ctrl disableClient "$code" >/dev/null
  echo "Da tao tai khoan MQTT mau $code"
done
echo "Tai khoan MQTT mau da san sang"
