#!/bin/sh
# Chế độ demo LAN (Linux/macOS): lấy IPv4 của card Wi-Fi thật, ghi vào MQTT_PUBLIC_HOST trong .env
# rồi khởi động lại device-service. Windows dùng set-lan-ip.ps1.
#
#   sh infra/scripts/set-lan-ip.sh
#   sh infra/scripts/set-lan-ip.sh --ip 192.168.43.10    # tự chọn IP
#   sh infra/scripts/set-lan-ip.sh --no-restart          # chỉ sửa .env
#
# Bỏ qua card ảo (docker, bridge, veth, VirtualBox, VMware, VPN...). Có nhiều card thì hỏi chọn.
# Sao lưu .env thành .env.bak, chỉ sửa đúng dòng MQTT_PUBLIC_HOST (chưa có thì thêm vào cuối).
set -e

ROOT=$(cd "$(dirname "$0")/../.." && pwd)
ENV_FILE="$ROOT/.env"
IP=""
RESTART=1
while [ $# -gt 0 ]; do
  case "$1" in
    --ip) [ $# -ge 2 ] || { echo "--ip cần giá trị" >&2; exit 1; }; IP="$2"; shift 2 ;;
    --no-restart) RESTART=0; shift ;;
    *) echo "Usage: $0 [--ip <IPv4>] [--no-restart]" >&2; exit 1 ;;
  esac
done

[ -f "$ENV_FILE" ] || { echo "Chưa có .env ở $ROOT. Tạo trước: cp .env.example .env" >&2; exit 1; }

VIRTUAL='^(lo|docker|br-|veth|virbr|vboxnet|vmnet|tun|tap|wg|tailscale|zt|utun|awdl|llw|bridge|gif|stf|anpi|ap[0-9])'

# Danh sách "iface ip loai", mỗi dòng một ứng viên
list_candidates() {
  if command -v ip >/dev/null 2>&1; then
    ip -4 -o addr show scope global | while read -r _ ifname _ cidr _; do
      printf '%s' "$ifname" | grep -Eq "$VIRTUAL" && continue
      kind=khac
      [ -d "/sys/class/net/$ifname/wireless" ] && kind=wifi
      echo "$ifname ${cidr%/*} $kind"
    done
  else
    # macOS: networksetup cho biết card nào là Wi-Fi
    wifi_dev=$(networksetup -listallhardwareports 2>/dev/null | awk '/Wi-Fi|AirPort/{getline; print $2}')
    for ifname in $(ifconfig -l); do
      printf '%s' "$ifname" | grep -Eq "$VIRTUAL" && continue
      addr=$(ipconfig getifaddr "$ifname" 2>/dev/null || true)
      [ -n "$addr" ] || continue
      kind=khac
      [ "$ifname" = "$wifi_dev" ] && kind=wifi
      echo "$ifname $addr $kind"
    done
  fi
}

if [ -z "$IP" ]; then
  CANDIDATES=$(list_candidates | grep -v ' 169\.254\.' || true)
  WIFI=$(printf '%s\n' "$CANDIDATES" | grep ' wifi$' || true)
  if [ -n "$WIFI" ] && [ "$(printf '%s\n' "$WIFI" | wc -l)" -eq 1 ]; then
    CHOSEN="$WIFI"
  elif [ -z "$CANDIDATES" ]; then
    echo "Không tìm thấy card mạng thật nào có IPv4. Máy đã vào hotspot chưa? Hoặc dùng --ip <IP>." >&2
    exit 1
  elif [ "$(printf '%s\n' "$CANDIDATES" | wc -l)" -eq 1 ]; then
    CHOSEN="$CANDIDATES"
  else
    echo "Có nhiều card mạng:"
    printf '%s\n' "$CANDIDATES" | awk '{ printf "  [%d] %-15s %s (%s)\n", NR, $2, $1, $3 }'
    printf "Chọn số thứ tự card cùng mạng với ESP32: "
    read -r answer
    CHOSEN=$(printf '%s\n' "$CANDIDATES" | sed -n "${answer}p")
    [ -n "$CHOSEN" ] || { echo "Lựa chọn không hợp lệ" >&2; exit 1; }
  fi
  IP=$(echo "$CHOSEN" | awk '{print $2}')
  echo "Card: $(echo "$CHOSEN" | awk '{print $1}')"
fi

if ! printf '%s' "$IP" | grep -Eq '^([0-9]{1,3}\.){3}[0-9]{1,3}$'; then
  echo "IP không hợp lệ: $IP" >&2
  exit 1
fi

cp "$ENV_FILE" "$ENV_FILE.bak"
if grep -q '^MQTT_PUBLIC_HOST=' "$ENV_FILE"; then
  # Ghi qua file tạm: sed -i khác nhau giữa GNU và BSD (macOS)
  sed "s/^MQTT_PUBLIC_HOST=.*/MQTT_PUBLIC_HOST=$IP/" "$ENV_FILE.bak" > "$ENV_FILE"
else
  [ -n "$(tail -c 1 "$ENV_FILE")" ] && echo >> "$ENV_FILE"
  echo "MQTT_PUBLIC_HOST=$IP" >> "$ENV_FILE"
fi
echo "Đã ghi MQTT_PUBLIC_HOST=$IP vào .env (bản sao lưu: .env.bak)"

if grep -q '^MQTT_PUBLIC_TLS=true' "$ENV_FILE"; then
  echo "Cảnh báo: MQTT_PUBLIC_TLS=true; chế độ demo LAN nên đặt MQTT_PUBLIC_TLS=false và MQTT_PUBLIC_PORT=1883." >&2
fi

if [ "$RESTART" = "1" ]; then
  (cd "$ROOT" && docker compose up -d device-service) ||
    echo "docker compose thất bại (Docker đã chạy chưa?). .env đã được sửa." >&2
fi

cat <<EOF

=== Thiết bị ESP32 (lệnh Serial, hoặc mục Nâng cao của cổng cấu hình) ===
  config set mqtt_host $IP
  config set mqtt_port 1883
  config set mqtt_tls off
  reboot

=== App điện thoại (cùng hotspot) ===
  API:       http://$IP/api/v1
  WebSocket: ws://$IP/ws/...

Nhớ mở tường lửa cho cổng 1883 (MQTT) và 80 (Nginx) nếu máy có bật tường lửa.
Laptop Windows: dùng set-lan-ip.ps1, lệnh mở cổng in ở cuối script đó.
EOF
