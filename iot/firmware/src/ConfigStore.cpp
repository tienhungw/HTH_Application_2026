// Lưu cấu hình mạng trong NVS (thư viện Preferences của core Arduino-ESP32).
// Lệnh Serial (core 1) và trang cấu hình (core 0) có thể ghi cùng lúc nên mọi thao tác đi qua một mutex.
// Ghi flash làm cả hai core dừng chốc lát (vài ms tới vài chục ms); FIFO MAX30102 giữ được 320 ms nên
// không mất mẫu trong điều kiện bình thường. Chỉ ghi khi người dùng lưu cấu hình, không ghi trong vòng lặp.

#include <Preferences.h>
#include <freertos/FreeRTOS.h>
#include <freertos/semphr.h>

#include "AppShared.h"

using namespace DeviceConfig;

namespace {

constexpr char NAMESPACE[] = "hth-net";
constexpr char KEY_WIFI_SSID[] = "wifi_ssid";
constexpr char KEY_WIFI_PASS[] = "wifi_pass";
constexpr char KEY_MQTT_HOST[] = "mqtt_host";
constexpr char KEY_MQTT_PORT[] = "mqtt_port";
constexpr char KEY_MQTT_TLS[] = "mqtt_tls";
constexpr char KEY_MQTT_PASS[] = "mqtt_pass";

// Hằng số biên dịch phải qua được cùng phép kiểm tra như giá trị nhập lúc chạy
static_assert(sizeof(NetworkConfig::WIFI_SSID) - 1 <= SSID_MAX, "WIFI_SSID qua 32 byte");
static_assert(sizeof(NetworkConfig::WIFI_PASSWORD) - 1 <= WIFI_PASS_MAX, "WIFI_PASSWORD qua 63 ky tu");
static_assert(sizeof(NetworkConfig::MQTT_HOST) - 1 <= HOST_MAX, "MQTT_HOST qua dai");
static_assert(sizeof(NetworkConfig::MQTT_PASSWORD) - 1 <= MQTT_PASS_MAX, "MQTT_PASSWORD qua dai");
static_assert(NetworkConfig::MQTT_PORT >= 1, "MQTT_PORT phai trong khoang 1-65535");

SemaphoreHandle_t mutex = nullptr;

class Lock {
 public:
  Lock() { xSemaphoreTake(mutex, portMAX_DELAY); }
  ~Lock() { xSemaphoreGive(mutex); }
};

bool readString(Preferences &prefs, const char *key, char *buffer, size_t size) {
  if (!prefs.isKey(key)) return false;
  buffer[0] = '\0';
  prefs.getString(key, buffer, size);
  return true;
}

bool putString(const char *key, const char *value) {
  Lock lock;
  Preferences prefs;
  if (!prefs.begin(NAMESPACE, false)) return false;
  const size_t written = prefs.putString(key, value);
  prefs.end();
  // putString trả số byte đã ghi; chuỗi rỗng ghi thành công cũng trả 0
  return written == strlen(value);
}

}  // namespace

namespace ConfigStore {

void begin() {
  if (!mutex) mutex = xSemaphoreCreateMutex();
}

Settings compiledDefaults() {
  Settings s = {};
  copyText(s.wifiSsid, sizeof(s.wifiSsid), NetworkConfig::WIFI_SSID);
  copyText(s.wifiPass, sizeof(s.wifiPass), NetworkConfig::WIFI_PASSWORD);
  copyText(s.mqttHost, sizeof(s.mqttHost), NetworkConfig::MQTT_HOST);
  s.mqttPort = NetworkConfig::MQTT_PORT;
  s.mqttTls = NetworkConfig::MQTT_TLS;
  copyText(s.mqttPass, sizeof(s.mqttPass), NetworkConfig::MQTT_PASSWORD);
  return s;
}

Settings load(uint8_t *fromNvs, uint8_t *invalid) {
  Stored stored = {};
  {
    Lock lock;
    Preferences prefs;
    // Lần đầu (chưa từng lưu) namespace chưa tồn tại: begin chỉ đọc trả false, dùng toàn bộ mặc định
    if (prefs.begin(NAMESPACE, true)) {
      Settings &v = stored.values;
      if (readString(prefs, KEY_WIFI_SSID, v.wifiSsid, sizeof(v.wifiSsid))) stored.present |= WIFI_SSID;
      if (readString(prefs, KEY_WIFI_PASS, v.wifiPass, sizeof(v.wifiPass))) stored.present |= WIFI_PASS;
      if (readString(prefs, KEY_MQTT_HOST, v.mqttHost, sizeof(v.mqttHost))) stored.present |= MQTT_HOST;
      if (readString(prefs, KEY_MQTT_PASS, v.mqttPass, sizeof(v.mqttPass))) stored.present |= MQTT_PASS;
      if (prefs.isKey(KEY_MQTT_PORT)) {
        v.mqttPort = prefs.getUShort(KEY_MQTT_PORT, 0);
        stored.present |= MQTT_PORT;
      }
      if (prefs.isKey(KEY_MQTT_TLS)) {
        v.mqttTls = prefs.getBool(KEY_MQTT_TLS, false);
        stored.present |= MQTT_TLS;
      }
      prefs.end();
    }
  }
  Settings out;
  const uint8_t mask = resolve(stored, compiledDefaults(), &out, invalid);
  if (fromNvs) *fromNvs = mask;
  return out;
}

bool setWifi(const char *ssid, const char *password) {
  if (!putString(KEY_WIFI_SSID, ssid)) return false;
  return password == nullptr || putString(KEY_WIFI_PASS, password);
}

bool setMqttHost(const char *host) { return putString(KEY_MQTT_HOST, host); }

bool setMqttPassword(const char *password) { return putString(KEY_MQTT_PASS, password); }

bool setMqttPort(uint16_t port) {
  Lock lock;
  Preferences prefs;
  if (!prefs.begin(NAMESPACE, false)) return false;
  const bool ok = prefs.putUShort(KEY_MQTT_PORT, port) == sizeof(uint16_t);
  prefs.end();
  return ok;
}

bool setMqttTls(bool tls) {
  Lock lock;
  Preferences prefs;
  if (!prefs.begin(NAMESPACE, false)) return false;
  const bool ok = prefs.putBool(KEY_MQTT_TLS, tls) == 1;
  prefs.end();
  return ok;
}

bool clearWifi() {
  if (!putString(KEY_WIFI_SSID, "")) return false;
  Lock lock;
  Preferences prefs;
  if (!prefs.begin(NAMESPACE, false)) return false;
  if (prefs.isKey(KEY_WIFI_PASS)) prefs.remove(KEY_WIFI_PASS);
  prefs.end();
  return true;
}

bool clearAll() {
  Lock lock;
  Preferences prefs;
  if (!prefs.begin(NAMESPACE, false)) return false;
  const bool ok = prefs.clear();
  prefs.end();
  return ok;
}

}  // namespace ConfigStore
