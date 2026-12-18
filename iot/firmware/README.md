# Firmware ESP32 + MAX30102 + GPS NEO-M8N (1.2.0)

Đọc nhịp tim và vị trí GPS, in báo cáo qua Serial mỗi 2 giây và gửi dữ liệu lên `device-service` qua MQTT.
Chưa tính SpO₂, chưa lưu lịch sử trên thiết bị.
Tổng quan: [`iot/README.md`](../README.md).

**Mới ở 1.2.0:** Wi-Fi, địa chỉ broker và mật khẩu MQTT lưu trong NVS của ESP32, đổi lúc chạy qua **cổng cấu hình**
(Wi-Fi `HTH-Setup-xxxx`) hoặc **lệnh Serial**; hỗ trợ **TLS** (cổng 8883, kiểm tra chứng chỉ Let's Encrypt) để chạy
với tên miền thật; lệnh `diag` để chẩn đoán nhịp tim. Đổi mạng hay đổi IP không còn phải nạp lại firmware.
Hợp đồng MQTT (mã thiết bị, topic, payload, Last Will, chu kỳ gửi) giữ nguyên như 1.1.0.

## Mã thiết bị

Lúc khởi động, firmware in ra Serial:

```text
[THIET BI] Ma thiet bi: hth-246f28abcdef (admin dung ma nay de dang ky, nguoi dung nhap ma nay de ghep noi)
[THIET BI] MAC Wi-Fi: 24:6F:28:AB:CD:EF (bo dau ':' va doi chu thuong phai trung phan sau 'hth-')
```

Mã thiết bị là `hth-` + MAC Wi-Fi (12 hex chữ thường), cũng hiện trên trang cấu hình. Admin dùng mã này để đăng ký;
người dùng nhập **chính mã này** trong app để ghép nối. Client ID, username MQTT và hai topic do firmware tự sinh.

## Biên dịch và nạp

Mở thư mục `iot/firmware` bằng PlatformIO (VS Code) hoặc chạy trong thư mục này:

```text
pio run -e esp32dev                    # biên dịch
pio run -e esp32dev -t upload          # nạp (nhiều cổng COM: thêm --upload-port COMx)
pio device monitor -b 115200           # mở Serial (thêm --port COMx); gõ lệnh rồi Enter
pio test -e native                     # kiểm thử trên máy tính, không cần ESP32
```

Không cần tạo `include/NetworkConfig.h`: không có file này thì firmware dùng giá trị trong `NetworkConfig.example.h`
(máy chủ `mqtt.example.com:8883`, TLS bật). Khi có tên miền thật, hoặc muốn đổi `SETUP_AP_PASSWORD` / `SETUP_PIN`
của nhóm, chép `copy include\NetworkConfig.example.h include\NetworkConfig.h` rồi sửa (file này nằm trong
`.gitignore`). **Máy còn `NetworkConfig.h` của bản 1.1.0 thì xóa đi hoặc chép lại từ bản mẫu**, nếu không sẽ lỗi biên
dịch thiếu `MQTT_TLS`, `SETUP_PIN`.

Thứ tự ưu tiên lúc chạy: giá trị đã lưu trong NVS → hằng số trong `NetworkConfig.h`. Nạp lại firmware **không** xóa NVS.

## Quy trình A — Chuẩn bị thiết bị (nhóm làm một lần, trước khi giao)

1. **Nạp firmware** (mục trên). Nên đặt sẵn tên miền thật trong `NetworkConfig.h` để không phải nhập tay từng máy.
2. **Lấy mã thiết bị** trên Serial (`[THIET BI] Ma thiet bi: hth-...`) hoặc trên trang cấu hình.
3. **Admin đăng ký** `POST /api/v1/admin/devices` với `deviceCode` đó, lưu lại `result.mqtt.password`
   (chỉ hiện một lần). Response cũng có `mqtt.host`, `mqtt.port`, `mqtt.tls` để đối chiếu.
4. **Nhập mật khẩu MQTT**, một trong hai cách:
   - Serial: `config set mqtt_pass <mật khẩu>` rồi `reboot`;
   - Trang cấu hình → mục **Nâng cao** → nhập `SETUP_PIN` → điền "Mật khẩu MQTT" → Lưu.
   Nếu máy chủ khác mặc định thì đặt thêm `mqtt_host`, `mqtt_port`, `mqtt_tls` cùng lúc. Kiểm tra bằng `config show`.
5. **Dán nhãn** mặt sau thiết bị: mã `hth-...` và mật khẩu Wi-Fi cài đặt (`SETUP_AP_PASSWORD`).

Thử ngay trước khi giao: cho thiết bị vào một hotspot (Quy trình B), Serial phải báo `MQTT: DA KET NOI`.

## Quy trình B — Người dùng

1. Bật thiết bị. Lần đầu (chưa có Wi-Fi) thiết bị tự phát Wi-Fi cài đặt `HTH-Setup-xxxx` (4 ký tự cuối của mã).
2. Trên điện thoại bật **điểm phát sóng (hotspot) 2,4 GHz** có dữ liệu di động.
3. Dùng điện thoại (hoặc máy khác) kết nối Wi-Fi `HTH-Setup-xxxx`, mật khẩu in trên nhãn. Trang cài đặt thường tự bật;
   nếu không, mở `http://192.168.4.1`.
4. Bấm **Quét mạng Wi-Fi**, chọn hotspot của mình, nhập mật khẩu, **Lưu và khởi động lại**. Thiết bị vào hotspot,
   đồng bộ giờ và kết nối máy chủ.
5. Trong app, **ghép nối** bằng mã thiết bị trên nhãn (cũng hiện ở đầu trang cài đặt).

Đổi hotspot sau này: giữ nút **BOOT** 3 giây khi thiết bị đang chạy để mở lại trang cài đặt. Nếu Wi-Fi đã lưu không
vào được trong khoảng 1 phút sau khi bật nguồn, trang cài đặt cũng tự mở.

## Cổng cấu hình (config portal)

| | |
|---|---|
| Tự mở khi | chưa có Wi-Fi; hoặc Wi-Fi đã lưu không vào được sau `WIFI_MAX_ATTEMPTS` lần (6 × 10 giây ≈ 1 phút) **kể từ lúc bật nguồn** |
| Mở bằng tay | giữ nút **BOOT** (GPIO 0) 3 giây khi thiết bị đang chạy; hoặc lệnh Serial `portal` |
| Wi-Fi | `HTH-Setup-<4 hex cuối MAC>`, mật khẩu `SETUP_AP_PASSWORD` (WPA2, 8–63 ký tự, kiểm tra lúc biên dịch) |
| Trang | `http://192.168.4.1`, captive DNS trả mọi tên miền về địa chỉ này để điện thoại tự bật trang |
| Trang chính | mã thiết bị, trạng thái cảm biến (ngón tay, GPS), quét mạng, nhập SSID/mật khẩu, xóa Wi-Fi |
| Nâng cao | máy chủ, cổng, TLS, mật khẩu MQTT; cần `SETUP_PIN`, sai 5 lần khóa 5 phút; `SETUP_PIN` rỗng thì ẩn hẳn |
| Mật khẩu | không bao giờ gửi về trình duyệt; ô để trống = giữ giá trị cũ (Wi-Fi: chỉ khi giữ nguyên tên mạng) |
| Sau khi lưu | thiết bị khởi động lại sau 1,5 giây |
| Hết chờ | mở vì lỗi Wi-Fi mà 5 phút không ai kết nối thì tự thử lại Wi-Fi đã lưu (hotspot có thể chỉ tắt tạm) |

Đang ở cổng cấu hình thì không gửi MQTT; cảm biến và báo cáo Serial vẫn chạy (portal chạy ở core 0, cảm biến ở core 1).
Lưu ý: giữ BOOT **trong lúc cấp điện / bấm EN** sẽ đưa ESP32 vào chế độ nạp firmware (chân strapping), nên phải nhấn
**sau khi** thiết bị đã khởi động. Mất Wi-Fi giữa buổi chạy (đã từng kết nối) thì thiết bị chỉ thử lại, không mở cổng
cấu hình, để không làm gián đoạn việc gửi dữ liệu khi hotspot quay lại.

## Lệnh qua Serial

Mở `pio device monitor -b 115200`, gõ lệnh rồi Enter. Tên hoặc mật khẩu có khoảng trắng thì đặt trong `"..."`.
Dòng dài quá 159 ký tự bị bỏ. Đọc Serial không chặn (tối đa 64 ký tự mỗi vòng lặp) nên không ảnh hưởng vòng đọc cảm biến.

| Lệnh | Tác dụng |
|---|---|
| `help` | Danh sách lệnh |
| `config show` | Cấu hình hiện tại, mỗi trường ghi `[NVS]` hay `[mac dinh]`; mật khẩu chỉ hiện "da dat/chua dat" |
| `config set wifi <ssid> [mật_khẩu]` | Ví dụ `config set wifi "Phone cua Nam" "12345678"`; bỏ mật khẩu = mạng mở |
| `config set mqtt_host <x>` | Tên miền hoặc IP, không có `mqtt://`, không có cổng |
| `config set mqtt_port <n>` | 1–65535 (8883 thật, 1883 demo) |
| `config set mqtt_tls on\|off` | |
| `config set mqtt_pass <x>` | Mật khẩu MQTT admin nhận khi đăng ký |
| `config reset` | Xóa mọi giá trị NVS, quay về hằng số biên dịch |
| `portal` | Mở cổng cấu hình |
| `diag on` / `diag off` | Mỗi giây in IR thô, ngón tay, số nhịp nhận/loại kèm lý do, heap và stack task mạng |
| `reboot` | Khởi động lại. **Thay đổi cấu hình chỉ có hiệu lực sau `reboot`** |

Firmware không in lại dòng lệnh hay mật khẩu. Lưu ý terminal tự hiện ký tự bạn gõ (local echo) thì mật khẩu vẫn
hiện trên màn hình của chính bạn.

Dòng `diag` mẫu:

```text
[DIAG] IR=112345 min=111020 max=113900 dao_dong/4~720 mau=100 | ngon_tay=CO | dinh=1 nhan=1 loai[moc=0 som=0 cham=0 khong_ngon=0 on_dinh=0] het_han=0 | BPM=74.2 | heap=182000 min=150000 | stack_mang_con=4000
```

- `dinh`: số đỉnh `checkForBeat()` (thư viện SparkFun) phát hiện; `nhan`: số nhịp được `BeatTracker` chấp nhận.
- `loai`: `moc` = nhịp đầu chỉ làm mốc, `som` = khoảng nhịp < 273 ms, `cham` = khoảng nhịp > 1,5 giây (bắt đầu lại),
  `khong_ngon` / `on_dinh` = đỉnh bị bỏ vì chưa có ngón tay / đang ổn định 1 giây đầu.
- `dao_dong/4`: (IR max − IR min)/4 trong 1 giây, ước lượng thô biên độ đưa vào thư viện. Thư viện SparkFun 1.1.2 chỉ
  nhận đỉnh khi dao động tín hiệu đã lọc nằm trong khoảng 20–1000 (`heartRate.cpp`); `dinh` luôn 0 thì xem số này.
- Ngưỡng IR và thuật toán **chưa** chỉnh ở 1.2.0: cần số đo `diag` từ phần cứng thật trước.

## Chế độ demo LAN

Laptop chạy Docker, ESP32 và điện thoại cùng một hotspot 2,4 GHz:

1. Trên laptop (thư mục gốc DoAn2026): `powershell -ExecutionPolicy Bypass -File infra\scripts\set-lan-ip.ps1`
   (Linux/macOS: `sh infra/scripts/set-lan-ip.sh`). Script in IP LAN và cập nhật `MQTT_PUBLIC_HOST` trong `.env`.
2. Trên thiết bị (Serial): `config set mqtt_host <IP>`, `config set mqtt_port 1883`, `config set mqtt_tls off`,
   `reboot` — hoặc làm trong mục **Nâng cao** của trang cấu hình.
3. Mở tường lửa Windows cổng 1883 (PowerShell quyền Administrator):
   `New-NetFirewallRule -DisplayName "MQTT 1883" -Direction Inbound -Protocol TCP -LocalPort 1883 -Action Allow`.
   Hotspot nên đặt là mạng **Private** trong Windows.

IP hotspot đổi thì chỉ cần lặp lại bước 1–2, không nạp lại firmware.

**mDNS (tùy chọn, chưa kiểm chứng):** nếu `mqtt_host` kết thúc bằng `.local` (ví dụ `laptop-nam.local`) và TLS tắt,
firmware phân giải bằng `MDNS.queryHost`, nhớ IP và phân giải lại khi kết nối thất bại. Chưa kiểm chứng Windows có trả
lời mDNS trên mạng hotspot hay không; cách chắc chắn là đặt thẳng IP như trên.

## TLS (triển khai thật)

- `mqtt_tls = on` dùng `WiFiClientSecure`, kiểm tra chứng chỉ broker bằng chứng chỉ gốc **ISRG Root X1** và
  **ISRG Root X2** nhúng trong `include/CaCerts.h` (nguồn, ngày hết hạn và vân tay SHA-256 ghi trong file).
  `mqtt_host` phải đúng tên trên chứng chỉ (`mqtt.<tên-miền>`), không dùng IP.
- Không bao giờ bỏ qua kiểm tra chứng chỉ trong bản chính thức. Chỉ để debug với chứng chỉ tự ký mới bật cờ biên
  dịch `-DHTH_TLS_INSECURE_DEBUG=1` (dòng mẫu trong `platformio.ini`); Serial sẽ in cảnh báo lớn mỗi lần khởi động.
- TLS cần giờ đúng: firmware chờ NTP; chưa có NTP mà GPS có ngày giờ thì đặt đồng hồ theo GPS; không có cả hai thì
  không bắt tay TLS và nhắc `[TLS] Chua ket noi: cho gio dung ...` mỗi 15 giây.
- Bắt tay TLS chạy trong task mạng (core 0, stack 10240 byte — bản 1.1.0 là 6144, tăng vì mbedTLS dùng nhiều stack;
  kiểm tra `stack_mang_con` trong `diag`), không chặn vòng đọc FIFO của MAX30102 ở core 1.
- Lỗi kết nối được tách riêng: `[DNS]` không phân giải được tên miền, `[TLS]` bắt tay thất bại (in mã mbedTLS),
  `[MQTT] ... state=4/5` broker từ chối.

## Xử lý sự cố

| Dấu hiệu trên Serial | Nguyên nhân thường gặp | Cách xử lý |
| --- | --- | --- |
| `Chua cau hinh, thieu: ...` | Trường đó chưa đặt | `config show`, rồi `config set ...` hoặc trang cấu hình. Thiếu `mqtt_pass` là bình thường trước khi admin đăng ký |
| `Che do: CONG CAU HINH` | Chưa có Wi-Fi, Wi-Fi lỗi, hoặc vừa giữ BOOT | Kết nối `HTH-Setup-xxxx`, mở `http://192.168.4.1` |
| Lặp `[WiFi] Dang ket noi ...` | Sai SSID/mật khẩu, hotspot ở 5 GHz, hotspot tắt khi màn hình khóa | Kiểm tra tên, chuyển hotspot sang 2,4 GHz; sau ~1 phút trang cấu hình tự mở |
| `[DNS] Khong phan giai duoc ten mien` | Hotspot không có Internet, bản ghi DNS `mqtt` chưa tạo/chưa lan truyền, gõ sai `mqtt_host` | Bật dữ liệu di động; `nslookup mqtt.<tên-miền>` trên máy tính |
| `[TLS] Chua ket noi: cho gio dung` | Chưa đồng bộ NTP và GPS chưa có giờ | Kiểm tra Internet của hotspot; ra chỗ thoáng cho GPS |
| `[TLS] ... ma mbedTLS -9984` (`-0x2700`) | Chứng chỉ không hợp lệ: sai tên miền, chứng chỉ tự ký, giờ sai | `mqtt_host` phải là `mqtt.<tên-miền>`; kiểm tra chứng chỉ trên VPS (`deploy/README.md`) |
| `[TLS] ...` mã khác | Cổng 8883 đóng, Mosquitto chưa có listener TLS, đang trỏ vào broker demo không TLS | `config show`: thật = 8883 + TLS bật; demo = 1883 + TLS tắt |
| `state=-2` (không TLS) | Sai `mqtt_host`/cổng, tường lửa chặn 1883, laptop khác hotspot, Mosquitto chưa chạy | Chạy lại `set-lan-ip`, mở cổng 1883, `docker compose ps` |
| `state=-4` (hết thời gian) | Mạng chập chờn hoặc broker quá tải | Đưa thiết bị lại gần, RSSI nên tốt hơn -75 dBm |
| `state=4` (sai thông tin) | Mật khẩu MQTT sai hoặc đã bị cấp lại | Admin cấp lại, `config set mqtt_pass <mới>`, `reboot` |
| `state=5` (không có quyền) | Thiết bị chưa đăng ký, mã đăng ký khác mã Serial, thiết bị bị vô hiệu hóa | So mã trên Serial với trang admin; bật lại thiết bị nếu bị vô hiệu |
| Kết nối được rồi rớt liên tục | Hai thiết bị cùng mã/mật khẩu, hoặc admin vừa vô hiệu hóa | Mỗi ESP32 có mã riêng theo MAC; kiểm tra trang admin |
| Trang Nâng cao báo "Sai PIN quá 5 lần" | Nhập sai `SETUP_PIN` 5 lần | Chờ 5 phút; hoặc dùng lệnh Serial (không cần PIN) |
| Quên `SETUP_PIN` | | Xem `NetworkConfig.h` của nhóm; hoặc cắm USB dùng lệnh `config set ...` |
| Không mở được trang cài đặt | Điện thoại tự rời Wi-Fi không có Internet | Tắt dữ liệu di động tạm thời, mở thẳng `http://192.168.4.1`; hoặc giữ BOOT 3 giây để mở lại |
| Đã kết nối nhưng `da gui` không tăng | Chưa có cả nhịp tim lẫn GPS | Đặt ngón tay lên cảm biến hoặc ra chỗ thoáng cho GPS |
| Có GPS nhưng `avg_bpm` luôn `null` | Chưa nhận ngón tay (IR < 20000), không phát hiện được đỉnh, hoặc nhịp bị loại | `diag on`, xem `ngon_tay`, `dinh`, `loai[...]` (mục Lệnh qua Serial) |
| Lỗi biên dịch thiếu `MQTT_TLS` / `SETUP_PIN` | `NetworkConfig.h` cũ của 1.1.0 | Xóa hoặc chép lại từ `NetworkConfig.example.h` |
| Ghép nối báo mã không hợp lệ | Gõ nhầm mã, hoặc mã chưa được admin đăng ký | Nhập đúng mã trên nhãn; chấp nhận cả chữ hoa và dấu `:` |

## Bản tin gửi lên

Mỗi 2 giây, nếu có nhịp tim hợp lệ **hoặc** tọa độ GPS còn mới (dưới 5 giây), ESP32 gửi lên `devices/<mã>/telemetry`:

```json
{"timestamp":"2026-10-30T04:21:05Z","avg_bpm":72.5,"latitude":21.028500,"longitude":105.854200}
```

- Thiếu số đo nào thì trường đó là `null`, để lộ trình GPS không bị đứt. Chỉ bỏ chu kỳ khi không có cả hai.
- `timestamp` là UTC theo đồng hồ hệ thống (NTP, hoặc đặt theo GPS khi chưa có NTP); không có giờ thì bỏ trường này
  và backend dùng giờ nhận.
- `avg_bpm` là trung bình tối đa bốn nhịp hợp lệ gần nhất.

Trên `devices/<mã>/status`: sau khi kết nối gửi `{"status":"online","firmware":"1.2.0"}` (retain); mỗi 5 giây
`{"status":"heartbeat"}`; Last Will `{"status":"offline"}` (retain) khi mất kết nối quá keepalive 10 giây. Khi chuyển
sang cổng cấu hình, firmware tự gửi `{"status":"offline"}` (retain) trước khi ngắt. Telemetry và heartbeat dùng QoS 0.
Mất Wi-Fi hoặc broker thì tự kết nối lại, chỉ giữ bản tin mới nhất và không gửi lại dữ liệu đã quá 3 giây.

## Đấu nối

| Tín hiệu trên module | ESP32 |
| --- | --- |
| MAX30102 SDA | GPIO 21 |
| MAX30102 SCL | GPIO 22 |
| GPS TX | GPIO 18 (RX của ESP32) |
| GPS RX | GPIO 19 (TX của ESP32) |
| Nút BOOT (có sẵn trên board) | GPIO 0 |
| GND các module | GND chung |

Cấp nguồn theo thông số của **board module đang dùng**; điện áp nguồn của board có thể khác điện áp của chip MAX30102
trần. Tín hiệu nối ESP32 phải tương thích logic 3,3 V. Chương trình chờ GPS phát NMEA ở 9600 baud.

## Cách xử lý dữ liệu

- MAX30102 chạy 400 mẫu/giây, trung bình 4 mẫu phần cứng, tạo **100 mẫu FIFO/giây**. Đọc con trỏ FIFO mỗi 5 ms;
  chỉ lấy các mẫu đang có và đưa từng mẫu vào thuật toán. Báo cáo chỉ đọc giá trị đã lưu.
- Mỗi mẫu tăng đồng hồ lấy mẫu 10 ms; BPM tính từ đồng hồ này. FIFO đầy hoặc thăm dò gián đoạn từ 250 ms thì
  khởi động lại cảm biến và phiên đo.
- IR 18 bit được dịch phải 2 bit trước khi đưa vào bộ lọc SparkFun (hàm ước lượng nền nhận 16 bit). Ngưỡng ngón tay
  áp dụng trên IR thô 18 bit: nhận khi IR ≥ 20000, bỏ khi IR < 18000.
- Sau khi nhận ngón tay chờ ổn định 1 giây. Nhịp đầu chỉ làm mốc; trung bình tối đa 4 BPM hợp lệ trong khoảng 40–220.
  Đỉnh quá sớm bị bỏ; khoảng nhịp quá dài bắt đầu lại; 3 giây không có nhịp hợp lệ thì BPM hết hiệu lực.
- GPS chỉ dùng tọa độ có tuổi dưới 5 giây khi UART còn nhận dữ liệu.

Các chân, thời gian chờ và ngưỡng nằm trong `namespace Config` ở `src/main.cpp`.

## Kiểm thử tự động trên máy tính

`pio test -e native` (lần đầu PlatformIO tải GCC MinGW và Unity) chạy hai bộ test, không cần ESP32:

- `test_beat_tracker`: lớp `BeatTracker` (mốc nhịp đầu, trung bình, vòng đệm, hết hạn, đỉnh sớm, nhịp chậm, biên,
  bộ đếm 32 bit quay vòng).
- `test_device_config`: kiểm tra cấu hình (host không rỗng, không `mqtt://`; cổng 1–65535; SSID ≤ 32 byte; mật khẩu
  WPA2 8–63 hoặc rỗng), thứ tự NVS → mặc định, tách lệnh Serial có ngoặc kép, thoát JSON, khóa PIN 5 lần/5 phút,
  đổi giờ GPS sang epoch, lý do loại nhịp của `BeatTracker`.

Không kiểm chứng được trên máy tính: cổng cấu hình, TLS với broker thật, mDNS, độ chính xác quang học.

## Kiểm tra trên phần cứng

| Tình huống | Kết quả cần quan sát |
| --- | --- |
| Khởi động không gắn MAX30102 | Báo lỗi kết nối/khởi tạo, thử lại mỗi 2 giây; GPS tiếp tục |
| Gắn cảm biến, chưa đặt ngón tay | Có IR thô, báo chưa đặt ngón tay, không hiện BPM cũ |
| Đặt ngón tay yên, `diag on` | `ngon_tay=CO`, `dinh` > 0, sau ít nhất hai nhịp hợp lệ mới có BPM; ghi lại các dòng `[DIAG]` |
| Bỏ ngón tay rồi đặt lại | Xóa trung bình trước; bắt đầu lại thời gian ổn định |
| GPS chưa phát / chưa định vị / mất cập nhật | Báo đúng từng trạng thái, sau 5 giây báo dữ liệu cũ |
| Thiết bị mới (NVS trống) | Mở `HTH-Setup-xxxx`; trang tự bật trên Android và iPhone; hiện mã thiết bị và trạng thái cảm biến |
| Quét mạng trên trang | Thấy hotspot 2,4 GHz; không thấy mạng 5 GHz |
| Lưu Wi-Fi đúng | Khởi động lại, vào hotspot, `NTP: DA DONG BO` |
| Lưu Wi-Fi sai mật khẩu | Thử 6 lần (~1 phút) rồi mở lại trang cấu hình |
| Giữ BOOT 3 giây khi đang chạy | Gửi offline, mở trang cấu hình |
| Nâng cao: sai PIN 5 lần | Khóa 5 phút; Serial báo khóa |
| Nâng cao: mở khóa | Hiện máy chủ/cổng/TLS, mật khẩu MQTT chỉ báo "đã đặt"; xem mã nguồn trang không có mật khẩu |
| Xóa cấu hình Wi-Fi | Khởi động lại vào trang cấu hình |
| TLS + broker thật, giờ đúng | `[MQTT] Da ket noi broker mqtt.<tên-miền>:8883 (TLS)`; backend báo ONLINE |
| TLS, `mqtt_host` là IP thay vì tên miền | `[TLS] ... -9984`, không gửi dữ liệu |
| TLS, hotspot không có Internet, GPS đã định vị | `[GIO] ... dat dong ho theo gio GPS`, sau đó mới bắt tay TLS (DNS vẫn cần Internet) |
| Chạy lâu với TLS, `diag on` | `stack_mang_con` > 1000 byte, `heap min` không giảm dần |
| Demo LAN (1883, TLS tắt) | Như bản 1.1.0 |
| `mqtt_host` dạng `.local` | Thử nghiệm: `[mDNS] ... -> <IP>` hoặc báo không tìm thấy |
| Tắt hotspot khi đang chạy | Báo mất Wi-Fi, chỉ thử lại (không mở trang cấu hình); ~15 giây sau backend báo OFFLINE |
| Rút nguồn ESP32 | Broker phát Last Will, backend chuyển OFFLINE trong khoảng 15 giây |

Ngưỡng IR phụ thuộc module, dòng LED, cách đặt ngón tay và ánh sáng; build thành công không xác nhận độ chính xác BPM.

## Bộ nhớ (kết quả `pio run -e esp32dev`, 16/11/2026)

| Bản | RAM tĩnh | Flash (phân vùng app 1,25 MB mặc định) |
|---|---|---|
| 1.1.0 | 47 112 B (14,4%) | 798 273 B (60,9%) |
| 1.2.0 | 51 444 B (15,7%) | 1 036 481 B (79,1%) |

Tăng chủ yếu do `WiFiClientSecure` (mbedTLS), `WebServer`, `DNSServer`, `ESPmDNS` và trang HTML. RAM tĩnh chưa tính heap
dùng lúc bắt tay TLS (cần đo bằng `diag on` trên phần cứng). Nếu sau này vượt dung lượng flash, có thể dùng
`board_build.partitions = huge_app.csv` (không còn OTA; firmware hiện không dùng OTA).

## Tệp chính

- `src/main.cpp`: cảm biến/GPS, task mạng (Wi-Fi, MQTT, TLS, NTP), lệnh Serial, báo cáo.
- `src/Portal.cpp`: cổng cấu hình (Wi-Fi cài đặt, captive DNS, trang web).
- `src/ConfigStore.cpp`: đọc/ghi NVS.
- `include/DeviceConfig.h`, `TextUtil.h`, `PinGuard.h`, `CivilTime.h`: logic thuần C++ có test native.
- `include/CaCerts.h`: chứng chỉ gốc Let's Encrypt.
- `include/BeatTracker.h`: tính BPM, độc lập phần cứng.
- `include/NetworkConfig.example.h`: giá trị mặc định lúc biên dịch.

Thư viện SparkFun 1.1.2 phát cảnh báo định nghĩa lại `I2C_BUFFER_LENGTH` khi biên dịch driver MAX30105 đi kèm. Dự án
dùng driver I²C riêng và chỉ gọi thuật toán `heartRate`; không sửa thư viện phụ thuộc.

Tham khảo cấu hình thanh ghi: [datasheet MAX30102, trang 13–19](https://www.analog.com/media/en/technical-documentation/data-sheets/MAX30102.pdf).
