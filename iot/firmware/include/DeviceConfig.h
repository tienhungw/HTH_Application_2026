#pragma once

// Cấu hình mạng lúc chạy: kiểm tra giá trị và chọn giữa NVS với hằng số biên dịch.
// Header thuần C++11, không phụ thuộc Arduino (giống BeatTracker.h) để test bằng `pio test -e native`.
// Phần đọc/ghi NVS thật (Preferences) nằm ở src/ConfigStore.cpp.

#include <stddef.h>
#include <stdint.h>
#include <string.h>

namespace DeviceConfig {

// Giới hạn theo chuẩn: SSID tối đa 32 byte, mật khẩu WPA2 dạng chữ 8-63 ký tự
constexpr size_t SSID_MAX = 32;
constexpr size_t WIFI_PASS_MIN = 8;
constexpr size_t WIFI_PASS_MAX = 63;
// Tên miền hoặc IP của broker, ví dụ mqtt.example.com, 192.168.43.10, laptop.local
constexpr size_t HOST_MAX = 100;
// Backend cấp mật khẩu Base64 của 24 byte (32 ký tự); để dư cho trường hợp đổi định dạng
constexpr size_t MQTT_PASS_MAX = 64;

enum class Error : uint8_t {
  Ok,
  Empty,       // bắt buộc nhưng để trống
  TooLong,
  TooShort,
  HasScheme,   // host có tiền tố kiểu mqtt://
  BadChar,     // ký tự không hợp lệ
  OutOfRange,  // cổng ngoài 1-65535
  NotNumber,
};

// Câu báo lỗi tiếng Việt không dấu cho Serial và trang cấu hình
inline const char *errorText(Error error) {
  switch (error) {
    case Error::Ok: return "hop le";
    case Error::Empty: return "khong duoc de trong";
    case Error::TooLong: return "qua dai";
    case Error::TooShort: return "qua ngan";
    case Error::HasScheme: return "khong ghi tien to nhu mqtt://, chi ghi ten mien hoac IP";
    case Error::BadChar: return "co ky tu khong hop le (chi dung chu, so, dau '.' va '-')";
    case Error::OutOfRange: return "phai trong khoang 1-65535";
    case Error::NotNumber: return "phai la so";
  }
  return "loi khong xac dinh";
}

// SSID: 1-32 byte (đếm byte UTF-8, không đếm ký tự)
inline Error checkSsid(const char *ssid) {
  if (!ssid || !ssid[0]) return Error::Empty;
  if (strlen(ssid) > SSID_MAX) return Error::TooLong;
  return Error::Ok;
}

// Mật khẩu Wi-Fi: rỗng (mạng mở) hoặc 8-63 ký tự theo WPA2
inline Error checkWifiPassword(const char *password) {
  if (!password) return Error::Ok;
  const size_t length = strlen(password);
  if (length == 0) return Error::Ok;
  if (length < WIFI_PASS_MIN) return Error::TooShort;
  if (length > WIFI_PASS_MAX) return Error::TooLong;
  return Error::Ok;
}

// Host: tên miền hoặc IPv4, không có tiền tố giao thức, không có cổng hay đường dẫn
inline Error checkHost(const char *host) {
  if (!host || !host[0]) return Error::Empty;
  if (strstr(host, "://")) return Error::HasScheme;
  const size_t length = strlen(host);
  if (length > HOST_MAX) return Error::TooLong;
  for (size_t i = 0; i < length; ++i) {
    const char c = host[i];
    const bool ok = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') ||
                    (c >= '0' && c <= '9') || c == '.' || c == '-';
    if (!ok) return Error::BadChar;
  }
  if (host[0] == '.' || host[0] == '-' || host[length - 1] == '.') return Error::BadChar;
  return Error::Ok;
}

inline Error checkPort(uint32_t port) {
  return port >= 1 && port <= 65535 ? Error::Ok : Error::OutOfRange;
}

// Đọc cổng từ chuỗi người dùng nhập; chỉ nhận chữ số, không nhận dấu hay khoảng trắng
inline Error parsePort(const char *text, uint16_t *port) {
  if (!text || !text[0]) return Error::Empty;
  uint32_t value = 0;
  for (const char *p = text; *p; ++p) {
    if (*p < '0' || *p > '9') return Error::NotNumber;
    value = value * 10 + static_cast<uint32_t>(*p - '0');
    if (value > 65535) return Error::OutOfRange;
  }
  const Error error = checkPort(value);
  if (error == Error::Ok && port) *port = static_cast<uint16_t>(value);
  return error;
}

// on/off, 1/0, true/false (không phân biệt hoa thường)
inline bool parseOnOff(const char *text, bool *value) {
  if (!text) return false;
  char lower[8] = {};
  size_t i = 0;
  for (; text[i] && i < sizeof(lower) - 1; ++i) {
    const char c = text[i];
    lower[i] = (c >= 'A' && c <= 'Z') ? static_cast<char>(c - 'A' + 'a') : c;
  }
  if (text[i]) return false;
  if (!strcmp(lower, "on") || !strcmp(lower, "1") || !strcmp(lower, "true")) {
    *value = true;
    return true;
  }
  if (!strcmp(lower, "off") || !strcmp(lower, "0") || !strcmp(lower, "false")) {
    *value = false;
    return true;
  }
  return false;
}

// Mật khẩu MQTT: rỗng nghĩa là chưa đặt; không chứa khoảng trắng hay ký tự điều khiển
inline Error checkMqttPassword(const char *password) {
  if (!password || !password[0]) return Error::Ok;
  const size_t length = strlen(password);
  if (length > MQTT_PASS_MAX) return Error::TooLong;
  for (size_t i = 0; i < length; ++i) {
    if (static_cast<unsigned char>(password[i]) <= ' ') return Error::BadChar;
  }
  return Error::Ok;
}

// Host kết thúc bằng ".local" thì phân giải bằng mDNS (chỉ dùng cho demo LAN)
inline bool isMdnsHost(const char *host) {
  if (!host) return false;
  static const char suffix[] = ".local";
  const size_t length = strlen(host);
  const size_t suffixLength = sizeof(suffix) - 1;
  if (length <= suffixLength) return false;
  const char *tail = host + length - suffixLength;
  for (size_t i = 0; i < suffixLength; ++i) {
    char c = tail[i];
    if (c >= 'A' && c <= 'Z') c = static_cast<char>(c - 'A' + 'a');
    if (c != suffix[i]) return false;
  }
  return true;
}

// Chép chuỗi có giới hạn, luôn kết thúc bằng '\0'. Trả false nếu nguồn bị cắt.
inline bool copyText(char *dest, size_t size, const char *src) {
  if (!dest || size == 0) return false;
  if (!src) src = "";
  const size_t length = strlen(src);
  const size_t n = length < size - 1 ? length : size - 1;
  memcpy(dest, src, n);
  dest[n] = '\0';
  return n == length;
}

struct Settings {
  char wifiSsid[SSID_MAX + 1];
  char wifiPass[WIFI_PASS_MAX + 1];
  char mqttHost[HOST_MAX + 1];
  uint16_t mqttPort;
  bool mqttTls;
  char mqttPass[MQTT_PASS_MAX + 1];
};

// Bit đánh dấu trường nào lấy từ NVS (còn lại là hằng số biên dịch)
enum Field : uint8_t {
  WIFI_SSID = 1 << 0,
  WIFI_PASS = 1 << 1,
  MQTT_HOST = 1 << 2,
  MQTT_PORT = 1 << 3,
  MQTT_TLS = 1 << 4,
  MQTT_PASS = 1 << 5,
};

// Giá trị đọc từ NVS; present có bit của trường đã có khóa trong NVS
struct Stored {
  uint8_t present;
  Settings values;
};

// Thứ tự ưu tiên: NVS -> hằng số NetworkConfig.h. Giá trị NVS hỏng (không qua kiểm tra) bị bỏ qua và
// đánh dấu trong *invalid để báo ra Serial. Trả về mask các trường thực sự lấy từ NVS.
inline uint8_t resolve(const Stored &stored, const Settings &defaults, Settings *out, uint8_t *invalid) {
  uint8_t fromNvs = 0;
  uint8_t bad = 0;
  *out = defaults;
  const Settings &s = stored.values;
  if (stored.present & WIFI_SSID) {
    // SSID rỗng trong NVS = người dùng đã xóa Wi-Fi: không quay về giá trị biên dịch
    if (!s.wifiSsid[0] || checkSsid(s.wifiSsid) == Error::Ok) {
      copyText(out->wifiSsid, sizeof(out->wifiSsid), s.wifiSsid);
      fromNvs |= WIFI_SSID;
    } else {
      bad |= WIFI_SSID;
    }
  }
  if (stored.present & WIFI_PASS) {
    if (checkWifiPassword(s.wifiPass) == Error::Ok) {
      copyText(out->wifiPass, sizeof(out->wifiPass), s.wifiPass);
      fromNvs |= WIFI_PASS;
    } else {
      bad |= WIFI_PASS;
    }
  }
  if (stored.present & MQTT_HOST) {
    if (checkHost(s.mqttHost) == Error::Ok) {
      copyText(out->mqttHost, sizeof(out->mqttHost), s.mqttHost);
      fromNvs |= MQTT_HOST;
    } else {
      bad |= MQTT_HOST;
    }
  }
  if (stored.present & MQTT_PORT) {
    if (checkPort(s.mqttPort) == Error::Ok) {
      out->mqttPort = s.mqttPort;
      fromNvs |= MQTT_PORT;
    } else {
      bad |= MQTT_PORT;
    }
  }
  if (stored.present & MQTT_TLS) {
    out->mqttTls = s.mqttTls;
    fromNvs |= MQTT_TLS;
  }
  if (stored.present & MQTT_PASS) {
    if (checkMqttPassword(s.mqttPass) == Error::Ok) {
      copyText(out->mqttPass, sizeof(out->mqttPass), s.mqttPass);
      fromNvs |= MQTT_PASS;
    } else {
      bad |= MQTT_PASS;
    }
  }
  if (invalid) *invalid = bad;
  return fromNvs;
}

inline void appendWord(char *buffer, size_t size, const char *word) {
  const size_t used = strlen(buffer);
  if (used + 1 >= size) return;
  if (used) {
    buffer[used] = ' ';
    buffer[used + 1] = '\0';
  }
  const size_t now = strlen(buffer);
  copyText(buffer + now, size - now, word);
}

// Ghi tên các trường bắt buộc còn trống (wifi_ssid mqtt_host mqtt_pass); trả true nếu đủ
inline bool listMissing(const Settings &settings, char *buffer, size_t size) {
  buffer[0] = '\0';
  if (!settings.wifiSsid[0]) appendWord(buffer, size, "wifi_ssid");
  if (!settings.mqttHost[0]) appendWord(buffer, size, "mqtt_host");
  if (!settings.mqttPass[0]) appendWord(buffer, size, "mqtt_pass");
  return buffer[0] == '\0';
}

}  // namespace DeviceConfig
