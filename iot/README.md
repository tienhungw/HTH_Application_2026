# IoT — thiết bị đo nhịp tim và GPS

Thiết bị đeo khi chạy: ESP32 đọc nhịp tim (MAX30102) và vị trí (GPS NEO-M8N), gửi lên backend qua MQTT
mỗi 2 giây. Thư mục này chứa firmware và công cụ theo dõi; phía server là `backend/device-service`.

| Thư mục | Nội dung |
|---|---|
| [`firmware/`](firmware/) | Dự án PlatformIO cho ESP32 (cấu hình Wi-Fi/MQTT lúc chạy, cổng cấu hình, TLS) |
| [`tools/mqtt_monitor.py`](tools/mqtt_monitor.py) | Xem trực tiếp bản tin của thiết bị trên broker (không cần cắm USB) |
| [`tools/samples/`](tools/samples/) | Dữ liệu thật ghi từ thiết bị `hth-14335c040d5c` ngày 08/11/2026 (23 bản tin, chỉ có GPS) |

## Phần cứng

| Tín hiệu trên module | ESP32 |
|---|---|
| MAX30102 SDA | GPIO 21 |
| MAX30102 SCL | GPIO 22 |
| GPS TX | GPIO 18 (RX của ESP32) |
| GPS RX | GPIO 19 (TX của ESP32) |
| Nút BOOT (có sẵn trên board) | GPIO 0 — giữ 3 giây lúc khởi động để vào cổng cấu hình |
| GND các module | GND chung |

Nguồn và mức logic: xem mục "Đấu nối" trong [README firmware](firmware/README.md#đấu-nối).

## Luồng dữ liệu

```text
ESP32 ──MQTT──▶ Mosquitto ──▶ device-service ──Kafka──▶ running-service ──WebSocket──▶ app
        devices/<mã>/telemetry   (lưu trạng thái,     device.telemetry-received   /ws/running/**
        devices/<mã>/status       kiểm tra quyền)     device.status-changed
```

- Mã thiết bị `hth-<MAC Wi-Fi>` vừa là client ID, username MQTT, vừa là mã người dùng nhập trong app để ghép nối.
- Telemetry mỗi 2 giây, heartbeat mỗi 5 giây, Last Will `offline` khi mất kết nối (khoảng 15 giây).
- Payload: [`firmware/src`](firmware/src) (bên gửi) và gói `Mqtt` của device-service (bên nhận).

## Hai chế độ chạy

| | Demo LAN | Triển khai thật |
|---|---|---|
| Máy chủ | Laptop chạy Docker | VPS có tên miền |
| Mạng | ESP32, điện thoại và laptop cùng một hotspot 2,4 GHz | ESP32 bắt hotspot 4G của người chạy, ra Internet |
| Địa chỉ broker | IP LAN của laptop, cổng **1883**, không TLS | `mqtt.<tên-miền>`, cổng **8883**, TLS |
| Địa chỉ API cho app | `http://<IP LAN>/api/v1` | `https://api.<tên-miền>/api/v1` |
| Đặt địa chỉ | `infra/scripts/set-lan-ip.ps1` (hoặc `.sh`), rồi đổi host trên thiết bị qua cổng cấu hình hoặc Serial | Theo [`deploy/README.md`](../deploy/README.md) |

Firmware 1.2.0 lưu Wi-Fi và địa chỉ broker trong bộ nhớ NVS của ESP32 nên đổi mạng hay đổi IP **không cần nạp lại**:
người dùng vào Wi-Fi `HTH-Setup-xxxx` để chọn hotspot, nhóm dùng lệnh Serial `config set ...` hoặc mục "Nâng cao"
của cổng cấu hình để đổi broker.

## Tìm tài liệu ở đâu

| Cần | Xem |
|---|---|
| Nạp firmware, chuẩn bị thiết bị, cổng cấu hình, lệnh Serial, xử lý sự cố | [`firmware/README.md`](firmware/README.md) |
| Xem bản tin thiết bị trên broker | `python iot/tools/mqtt_monitor.py --help` |
| Đặt IP LAN cho chế độ demo | `infra/scripts/set-lan-ip.ps1` / `.sh` |
| Triển khai lên VPS (tên miền, TLS, sao lưu) | [`deploy/README.md`](../deploy/README.md) |
