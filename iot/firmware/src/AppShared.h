#pragma once

// Khai báo dùng chung giữa main.cpp (cảm biến, mạng, lệnh Serial), ConfigStore.cpp (NVS) và Portal.cpp (trang cấu hình).

#include <Arduino.h>

#include "DeviceConfig.h"

// Không có include/NetworkConfig.h (file riêng của nhóm, nằm trong .gitignore) thì dùng giá trị trong bản mẫu
#if __has_include("NetworkConfig.h")
#include "NetworkConfig.h"
#else
#include "NetworkConfig.example.h"
#endif

// Lý do mở cổng cấu hình; core 1 (nút BOOT, lệnh Serial) yêu cầu, task mạng ở core 0 thực hiện
enum PortalReason : uint8_t {
  PORTAL_NONE = 0,
  PORTAL_NOT_CONFIGURED,  // chưa có Wi-Fi
  PORTAL_WIFI_FAILED,     // thử Wi-Fi WIFI_MAX_ATTEMPTS lần không được
  PORTAL_BUTTON,          // giữ nút BOOT 3 giây
  PORTAL_SERIAL,          // lệnh Serial "portal"
};

// Ảnh chụp trạng thái cảm biến cho trang cấu hình; core 1 ghi, core 0 đọc (khóa bên trong)
struct SensorSnapshot {
  bool sensorReady;
  bool fingerPresent;
  bool gpsUart;
  bool gpsFix;
  uint8_t satellites;
};
SensorSnapshot readSensorSnapshot();

// "hth-" + 12 hex + '\0'. Ghi một lần trong setup() trước khi tạo task mạng, sau đó chỉ đọc
extern char deviceCode[17];

namespace ConfigStore {
// Gọi một lần trong setup() trước khi task mạng chạy
void begin();
// Hằng số biên dịch trong NetworkConfig.h
DeviceConfig::Settings compiledDefaults();
// NVS -> mặc định biên dịch. fromNvs/invalid: mask DeviceConfig::Field (có thể nullptr)
DeviceConfig::Settings load(uint8_t *fromNvs = nullptr, uint8_t *invalid = nullptr);
// password == nullptr: giữ mật khẩu Wi-Fi đã lưu
bool setWifi(const char *ssid, const char *password);
bool setMqttHost(const char *host);
bool setMqttPort(uint16_t port);
bool setMqttTls(bool tls);
bool setMqttPassword(const char *password);
// Ghi SSID rỗng (khác với chưa từng cấu hình: không quay lại SSID biên dịch) và xóa mật khẩu Wi-Fi
bool clearWifi();
// Xóa mọi giá trị NVS, quay về hằng số biên dịch
bool clearAll();
}  // namespace ConfigStore

namespace Portal {
// Chạy trên task mạng (core 0). retryWhenIdle: không ai vào trang trong PORTAL_IDLE_RETRY_MS thì
// loop() trả false để thử lại Wi-Fi đã lưu
void begin(PortalReason reason, bool retryWhenIdle);
bool loop();
void end();
}  // namespace Portal
