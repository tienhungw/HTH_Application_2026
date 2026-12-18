#!/usr/bin/env python3
"""Hiển thị trực tiếp thông số cảm biến của thiết bị IoT nhận qua MQTT (không cần cắm USB).

ESP32 gửi lên broker Mosquitto của DoAn2026 mỗi 2 giây (telemetry) và mỗi 5 giây (heartbeat).
Script đăng nhập broker bằng tài khoản admin MQTT, nghe topic devices/<mã>/# và vẽ lại màn hình
mỗi 0,5 giây: trạng thái kết nối, nhịp tim, tọa độ GPS, độ trễ, số bản tin.

Cách chạy (PowerShell, từ thư mục gốc DoAn2026):
    python iot/tools/mqtt_monitor.py                              # mọi thiết bị đang gửi dữ liệu
    python iot/tools/mqtt_monitor.py --device hth-14335c040d5c    # chỉ một thiết bị
    python iot/tools/mqtt_monitor.py --csv iot/tools/samples/telemetry.csv   # ghi thêm từng bản tin ra CSV

    # Broker đã triển khai thật (TLS, cổng 8883); chứng chỉ Let's Encrypt dùng kho CA của hệ điều hành:
    python iot/tools/mqtt_monitor.py --host mqtt.example.com --tls
    # Chứng chỉ tự ký khi thử bản prod trên máy (deploy/make-selfsigned.sh):
    python iot/tools/mqtt_monitor.py --host mqtt.example.com --tls --cafile deploy/selfsigned/ca.crt

Hai cách nhận dữ liệu, chọn tự động:
  * paho-mqtt (pip install paho-mqtt): kết nối thẳng tới broker, chạy được từ máy khác (--host). Bắt buộc khi --tls.
  * docker: chạy mosquitto_sub trong container broker; không cần cài thêm, chỉ chạy trên máy có Docker.

Tài khoản: --user/--password, hoặc biến môi trường MQTT_ADMIN_USERNAME/MQTT_ADMIN_PASSWORD,
hoặc đọc từ file .env ở gốc DoAn2026 (mặc định, đổi bằng --env). Thông báo trên màn hình dùng
tiếng Việt không dấu để hiển thị đúng trên mọi terminal Windows.
"""
import argparse
import csv
import json
import os
import shutil
import subprocess
import sys
import threading
import time
from collections import deque
from datetime import datetime, timezone

# Script nằm ở <gốc DoAn2026>/iot/tools/: .env ở gốc repo, tính theo vị trí file để chạy được từ thư mục bất kỳ
DEFAULT_ENV = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..", ".env"))
DEFAULT_CONTAINER = "doan2026-mosquitto-1"
# Khớp backend: quá 15 giây không có bản tin nào thì coi là mất kết nối
OFFLINE_AFTER_S = 15
# Firmware gửi telemetry mỗi 2 giây; quá 6 giây không có là số đo đã cũ
STALE_TELEMETRY_S = 6
REFRESH_S = 0.5
BPM_WINDOW_S = 60


class DeviceState:
    def __init__(self, code):
        self.code = code
        self.live = False          # đã nhận bản tin mới (không phải bản tin retain cũ)
        self.status = None         # online / heartbeat / offline
        self.status_at = None      # time.monotonic() lúc nhận; None nếu chỉ có bản retain
        self.firmware = None
        self.telemetry = None
        self.telemetry_at = None
        self.last_message_at = None
        self.count = 0
        self.first_at = None
        self.bpm_history = deque()  # (monotonic, bpm) trong BPM_WINDOW_S giây gần nhất


class Monitor:
    def __init__(self, device_filter, csv_path):
        self.device_filter = device_filter
        self.devices = {}
        self.lock = threading.Lock()
        self.error = None
        self.csv_file = None
        self.csv_writer = None
        if csv_path:
            new_file = not os.path.exists(csv_path) or os.path.getsize(csv_path) == 0
            self.csv_file = open(csv_path, "a", newline="", encoding="utf-8")
            self.csv_writer = csv.writer(self.csv_file)
            if new_file:
                self.csv_writer.writerow(["received_at", "device_code", "timestamp", "avg_bpm", "latitude", "longitude"])

    def handle(self, topic, payload, retained):
        parts = topic.split("/")
        if len(parts) != 3 or parts[0] != "devices":
            return
        code, kind = parts[1], parts[2]
        if self.device_filter and code != self.device_filter:
            return
        try:
            data = json.loads(payload)
        except ValueError:
            return
        if not isinstance(data, dict):
            return
        now = time.monotonic()
        with self.lock:
            dev = self.devices.setdefault(code, DeviceState(code))
            if not retained:
                dev.live = True
                dev.last_message_at = now
            if kind == "status":
                dev.status = str(data.get("status") or "").lower() or None
                dev.status_at = None if retained else now
                if data.get("firmware"):
                    dev.firmware = str(data["firmware"])
            elif kind == "telemetry" and not retained:
                dev.telemetry = data
                dev.telemetry_at = now
                dev.count += 1
                if dev.first_at is None:
                    dev.first_at = now
                bpm = number(data.get("avg_bpm"))
                if bpm is not None:
                    dev.bpm_history.append((now, bpm))
                while dev.bpm_history and now - dev.bpm_history[0][0] > BPM_WINDOW_S:
                    dev.bpm_history.popleft()
                if self.csv_writer:
                    self.csv_writer.writerow([datetime.now().isoformat(timespec="seconds"), code,
                                              data.get("timestamp", ""), data.get("avg_bpm"),
                                              data.get("latitude"), data.get("longitude")])
                    self.csv_file.flush()


def number(value):
    return float(value) if isinstance(value, (int, float)) and not isinstance(value, bool) else None


def read_env(path):
    values = {}
    if path and os.path.isfile(path):
        with open(path, encoding="utf-8") as f:
            for line in f:
                line = line.strip()
                if line and not line.startswith("#") and "=" in line:
                    key, value = line.split("=", 1)
                    values[key.strip()] = value.strip()
    return values


# ------------------------------------------------------------------ nhận dữ liệu

def start_paho(monitor, args, topic):
    import paho.mqtt.client as mqtt

    client_id = f"monitor-{os.getpid()}"
    try:  # paho-mqtt 2.x bắt buộc chọn phiên bản callback
        client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2, client_id=client_id)
    except AttributeError:  # paho-mqtt 1.x
        client = mqtt.Client(client_id=client_id)
    client.username_pw_set(args.user, args.password)
    if args.tls:
        # Luôn kiểm tra chứng chỉ và tên máy chủ; không có --cafile thì dùng kho CA của hệ điều hành
        client.tls_set(ca_certs=args.cafile)

    def on_connect(c, userdata, flags, reason_code, *rest):
        code = getattr(reason_code, "value", reason_code)
        if code == 0:
            monitor.error = None
            c.subscribe(topic)
        else:
            monitor.error = f"Broker tu choi dang nhap (ma {reason_code}): kiem tra --user/--password"

    def on_disconnect(c, userdata, *rest):
        monitor.error = "Mat ket noi broker, dang thu lai..."

    client.on_connect = on_connect
    client.on_disconnect = on_disconnect
    client.on_message = lambda c, u, msg: monitor.handle(msg.topic, msg.payload.decode("utf-8", "replace"), msg.retain)
    client.reconnect_delay_set(1, 5)
    client.connect_async(args.host, args.port, keepalive=30)
    client.loop_start()
    scheme = "mqtts" if args.tls else "mqtt"
    return f"paho-mqtt -> {scheme}://{args.host}:{args.port}", client.loop_stop


def start_docker(monitor, args, topic):
    cmd = ["docker", "exec", args.container, "mosquitto_sub", "-h", "127.0.0.1", "-p", "1883",
           "-u", args.user, "-P", args.password, "-t", topic, "-F", "%r %t %p"]
    proc = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                            text=True, encoding="utf-8", errors="replace", bufsize=1)

    def reader():
        for line in proc.stdout:
            retained, _, rest = line.rstrip("\r\n").partition(" ")
            msg_topic, _, payload = rest.partition(" ")
            monitor.handle(msg_topic, payload, retained == "1")
        err = proc.stderr.read().strip()
        monitor.error = "mosquitto_sub da dung: " + (err or f"ma thoat {proc.wait()}") + \
            f" (Docker/container {args.container} co dang chay? sai mat khau?)"

    threading.Thread(target=reader, daemon=True).start()
    return f"docker exec {args.container} mosquitto_sub", proc.kill


# ------------------------------------------------------------------ hiển thị

def ago(seconds):
    if seconds is None:
        return "chua co"
    return f"{seconds:.1f} s truoc" if seconds < 120 else f"{seconds / 60:.0f} phut truoc"


def device_block(dev, now):
    lines = []
    age = None if dev.last_message_at is None else now - dev.last_message_at
    if dev.status == "offline" and (dev.status_at is None or dev.status_at >= (dev.telemetry_at or 0)):
        conn = "OFFLINE (broker phat Last Will: thiet bi mat ket noi)"
    elif age is not None and age <= OFFLINE_AFTER_S:
        conn = f"ONLINE (ban tin cuoi {ago(age)})"
    elif age is not None:
        conn = f"MAT TIN HIEU (khong co ban tin {age:.0f} s)"
    else:
        conn = f"chua nhan ban tin moi (trang thai luu tren broker: {dev.status or 'khong ro'})"
    lines.append(f"Thiet bi : {dev.code}    Firmware: {dev.firmware or '?'}")
    lines.append(f"  Ket noi   : {conn}")

    t = dev.telemetry
    t_age = None if dev.telemetry_at is None else now - dev.telemetry_at
    if t is None:
        lines.append("  Cam bien  : chua co telemetry (can nhip tim HOAC GPS con moi thi thiet bi moi gui)")
        return lines
    stale = t_age is not None and t_age > STALE_TELEMETRY_S
    if stale:
        lines.append(f"  !! So do da cu: khong co telemetry {t_age:.0f} s (gia tri ben duoi la lan cuoi)")

    bpm = number(t.get("avg_bpm"))
    lines.append("  Nhip tim  : " + (f"{bpm:5.1f} BPM" if bpm is not None
                                      else "--  (chua dat ngon tay / dang on dinh tin hieu)"))
    if dev.bpm_history:
        values = [v for _, v in dev.bpm_history]
        lines.append(f"              {BPM_WINDOW_S}s gan nhat: thap {min(values):.1f} | "
                     f"TB {sum(values) / len(values):.1f} | cao {max(values):.1f} ({len(values)} mau)")

    lat, lng = number(t.get("latitude")), number(t.get("longitude"))
    if lat is not None and lng is not None:
        lines.append(f"  Vi tri    : {lat:.6f}, {lng:.6f}")
        lines.append(f"              https://maps.google.com/?q={lat:.6f},{lng:.6f}")
    else:
        lines.append("  Vi tri    : --  (GPS chua dinh vi / mat tin hieu)")

    ts = t.get("timestamp")
    if ts:
        try:
            measured = datetime.fromisoformat(str(ts).replace("Z", "+00:00"))
            delay = (datetime.now(timezone.utc) - measured).total_seconds() - (t_age or 0)
            lines.append(f"  Thoi diem : {measured.astimezone().strftime('%H:%M:%S %d/%m/%Y')} "
                         f"(gio thiet bi) | tre truyen ~{max(delay, 0):.1f} s")
        except ValueError:
            lines.append(f"  Thoi diem : {ts} (sai dinh dang)")
    else:
        lines.append("  Thoi diem : thiet bi chua co gio NTP/GPS, backend dung gio nhan")

    rate = ""
    if dev.first_at is not None and dev.count > 1 and dev.telemetry_at > dev.first_at:
        rate = f" | trung binh {(dev.telemetry_at - dev.first_at) / (dev.count - 1):.1f} s/ban tin"
    lines.append(f"  Ban tin   : {dev.count} telemetry, cap nhat {ago(t_age)}{rate}")
    return lines


def render(monitor, source, show_all):
    now = time.monotonic()
    out = ["=" * 72,
           f" GIAM SAT CAM BIEN IOT QUA MQTT (khong day)      {datetime.now():%H:%M:%S %d/%m/%Y}",
           f" Nguon: {source}",
           " Ctrl+C de thoat",
           "=" * 72]
    if monitor.error:
        out += [f" LOI: {monitor.error}", ""]
    with monitor.lock:
        devices = [d for d in monitor.devices.values() if d.live or show_all]
        hidden = sum(1 for d in monitor.devices.values() if not d.live)
        for dev in sorted(devices, key=lambda d: d.code):
            out += device_block(dev, now) + [""]
    if not devices:
        target = monitor.device_filter or "devices/#"
        out += [f" Dang cho du lieu tu {target} ...",
                " - Thiet bi phai bat nguon, vao Wi-Fi va bao 'MQTT: DA KET NOI' tren Serial.",
                " - Telemetry chi gui khi co nhip tim hoac GPS; heartbeat van den moi 5 giay.", ""]
    if hidden and not show_all:
        out.append(f" ({hidden} thiet bi chi co trang thai cu luu tren broker, an di; dung --all de xem)")
    sys.stdout.write("\x1b[H\x1b[J" + "\n".join(out) + "\n")
    sys.stdout.flush()


def main():
    parser = argparse.ArgumentParser(description="Hien thi truc tiep thong so cam bien IoT qua MQTT")
    parser.add_argument("--device", help="ma thiet bi, vi du hth-14335c040d5c (mac dinh: tat ca)")
    parser.add_argument("--env", default=DEFAULT_ENV,
                        help="file .env de lay tai khoan MQTT admin (mac dinh: .env o goc DoAn2026)")
    parser.add_argument("--host", default="localhost", help="dia chi broker (cach paho)")
    parser.add_argument("--port", type=int, help="cong broker (mac dinh 1883, hoac 8883 khi --tls)")
    parser.add_argument("--tls", action="store_true", help="ket noi TLS (broker da trien khai that, cong 8883)")
    parser.add_argument("--cafile", help="file CA (PEM) de kiem tra chung chi broker; mac dinh dung kho CA he thong")
    parser.add_argument("--user")
    parser.add_argument("--password")
    parser.add_argument("--transport", choices=["auto", "paho", "docker"], default="auto")
    parser.add_argument("--container", default=DEFAULT_CONTAINER, help="ten container Mosquitto (cach docker)")
    parser.add_argument("--all", action="store_true", help="hien ca thiet bi chi co trang thai retain cu")
    parser.add_argument("--csv", help="ghi tung ban tin telemetry vao file CSV")
    args = parser.parse_args()

    if args.device:
        # Chuẩn hóa như backend: HTH-14:33:5C:... -> hth-14335c...
        raw = args.device.strip().lower()
        raw = raw[4:] if raw.startswith("hth-") else raw
        args.device = "hth-" + raw.replace(":", "").replace("-", "").replace(" ", "")

    env = read_env(args.env)
    args.user = args.user or os.environ.get("MQTT_ADMIN_USERNAME") or env.get("MQTT_ADMIN_USERNAME") or "mqtt-admin"
    args.password = args.password or os.environ.get("MQTT_ADMIN_PASSWORD") or env.get("MQTT_ADMIN_PASSWORD")
    if not args.password:
        sys.exit("Khong tim thay mat khau MQTT admin: dung --password hoac --env <duong dan .env cua DoAn2026>")

    if args.cafile and not args.tls:
        args.tls = True
    if args.cafile and not os.path.isfile(args.cafile):
        sys.exit(f"Khong tim thay file CA: {args.cafile}")
    if args.port is None:
        args.port = 8883 if args.tls else 1883

    transport = args.transport
    if transport == "auto":
        try:
            import paho.mqtt.client  # noqa: F401
            transport = "paho"
        except ImportError:
            transport = "docker"
    if args.tls and transport != "paho":
        # mosquitto_sub trong container nghe 1883 noi bo, khong di qua listener TLS
        sys.exit("--tls can paho-mqtt: chay 'pip install paho-mqtt' (cach docker chi dung cho broker tren may)")
    if transport == "docker" and not shutil.which("docker"):
        sys.exit("Khong co lenh docker va chua cai paho-mqtt: chay 'pip install paho-mqtt' roi thu lai")

    if os.name == "nt":
        os.system("")  # bật mã ANSI (xóa màn hình) trên console Windows
    try:
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    except AttributeError:
        pass

    monitor = Monitor(args.device, args.csv)
    topic = f"devices/{args.device}/#" if args.device else "devices/#"
    starter = start_paho if transport == "paho" else start_docker
    source, stop = starter(monitor, args, topic)
    try:
        while True:
            render(monitor, source, args.all)
            time.sleep(REFRESH_S)
    except KeyboardInterrupt:
        pass
    finally:
        stop()
        if monitor.csv_file:
            monitor.csv_file.close()
        print("\nDa dung giam sat.")


if __name__ == "__main__":
    main()
