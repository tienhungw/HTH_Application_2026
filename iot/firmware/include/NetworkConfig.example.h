#pragma once

#include <stdint.h>

// Giá trị MẶC ĐỊNH lúc biên dịch của firmware 1.2.0.
//
// Từ 1.2.0, Wi-Fi và địa chỉ broker được cấu hình lúc chạy và lưu trong NVS của ESP32 (cổng cấu hình
// Wi-Fi "HTH-Setup-xxxx" hoặc lệnh Serial "config set ..."). Thứ tự ưu tiên khi đọc: NVS -> hằng số dưới đây.
// Vì vậy KHÔNG cần điền Wi-Fi hay mật khẩu MQTT ở đây; đổi mạng, đổi IP không phải nạp lại firmware.
//
// Muốn đổi mặc định (ví dụ tên miền thật, PIN của nhóm): chép file này thành include/NetworkConfig.h rồi sửa:
//   copy include\NetworkConfig.example.h include\NetworkConfig.h
// NetworkConfig.h nằm trong .gitignore. Không có NetworkConfig.h thì firmware dùng chính file mẫu này.
namespace NetworkConfig {

// ---- Wi-Fi mặc định: để trống, người dùng chọn hotspot của mình qua cổng cấu hình ----
// Hotspot điện thoại BẮT BUỘC băng tần 2,4 GHz (ESP32 không bắt được 5 GHz)
constexpr char WIFI_SSID[] = "";
constexpr char WIFI_PASSWORD[] = "";

// ---- MQTT broker: mặc định cho bản TRIỂN KHAI THẬT (VPS + tên miền + TLS) ----
// [TODO] Thay example.com bằng tên miền thật của nhóm (bản ghi DNS mqtt.<tên-miền>, xem deploy/README.md).
// Không ghi tiền tố mqtt:// hay cổng vào MQTT_HOST.
constexpr char MQTT_HOST[] = "mqtt.example.com";
constexpr uint16_t MQTT_PORT = 8883;
constexpr bool MQTT_TLS = true;
//
// Chế độ DEMO LAN (laptop chạy Docker, cùng hotspot với ESP32), thay 3 dòng trên bằng:
//   constexpr char MQTT_HOST[] = "192.168.43.10";  // IP laptop: chạy infra/scripts/set-lan-ip.ps1 để lấy
//   constexpr uint16_t MQTT_PORT = 1883;
//   constexpr bool MQTT_TLS = false;
// Hoặc giữ nguyên file và đổi lúc chạy: config set mqtt_host <IP>, config set mqtt_port 1883, config set mqtt_tls off

// Mật khẩu MQTT của từng thiết bị (result.mqtt.password admin nhận khi đăng ký). Mỗi thiết bị một mật khẩu
// nên KHÔNG điền ở đây; nhập bằng "config set mqtt_pass <mật khẩu>" hoặc mục Nâng cao của cổng cấu hình.
constexpr char MQTT_PASSWORD[] = "";

// ---- Cổng cấu hình (config portal) ----
// [TODO] Đổi cả hai trước khi giao thiết bị. Mật khẩu Wi-Fi "HTH-Setup-xxxx" (WPA2: 8-63 ký tự),
// in lên nhãn dán cạnh mã thiết bị để người dùng vào được trang cấu hình
constexpr char SETUP_AP_PASSWORD[] = "hth-setup";
// PIN mở mục "Nâng cao" (máy chủ, cổng, TLS, mật khẩu MQTT). Chỉ nhóm/admin biết; người dùng cuối không cần.
// Sai 5 lần thì khóa 5 phút. Để trống = tắt hẳn mục Nâng cao trên trang web (vẫn dùng được lệnh Serial)
constexpr char SETUP_PIN[] = "246810";
// Wi-Fi không kết nối được sau từng ấy lần thử (mỗi lần cách WIFI_RETRY_MS) thì mở cổng cấu hình.
// 6 lần x 10 giây ~ 1 phút. Chỉ áp dụng khi chưa vào được Wi-Fi lần nào kể từ lúc bật nguồn.
constexpr uint8_t WIFI_MAX_ATTEMPTS = 6;
// Cổng cấu hình mở do lỗi Wi-Fi mà không ai kết nối vào trong khoảng này thì thử lại Wi-Fi đã lưu
constexpr uint32_t PORTAL_IDLE_RETRY_MS = 5UL * 60UL * 1000UL;

// ---- Hợp đồng MQTT với backend: không sửa ----
// Mã thiết bị = DEVICE_CODE_PREFIX + 12 hex chữ thường của MAC Wi-Fi, ví dụ hth-246f28abcdef
constexpr char DEVICE_CODE_PREFIX[] = "hth-";
// Topic = TOPIC_PREFIX + mã thiết bị + "/" + hậu tố, ví dụ devices/hth-246f28abcdef/telemetry
constexpr char TOPIC_PREFIX[] = "devices/";
constexpr char TELEMETRY_SUFFIX[] = "telemetry";
constexpr char STATUS_SUFFIX[] = "status";
constexpr char FIRMWARE_VERSION[] = "1.2.0";

// Keepalive 10 giây: broker phát Last Will (offline) trong khoảng 15 giây sau khi thiết bị mất điện
constexpr uint16_t MQTT_KEEPALIVE_S = 10;
// Bản tin telemetry khoảng 100 byte; backend bỏ bản tin trên 1 KB
constexpr uint16_t MQTT_BUFFER_SIZE = 512;
constexpr uint32_t TELEMETRY_INTERVAL_MS = 2000;
constexpr uint32_t HEARTBEAT_INTERVAL_MS = 5000;
constexpr uint32_t WIFI_RETRY_MS = 10000;
constexpr uint32_t MQTT_RETRY_MS = 5000;

// Giờ UTC cho trường timestamp và để kiểm tra chứng chỉ TLS; chưa đồng bộ thì dùng giờ GPS
constexpr char NTP_SERVER_1[] = "pool.ntp.org";
constexpr char NTP_SERVER_2[] = "time.google.com";

}  // namespace NetworkConfig
