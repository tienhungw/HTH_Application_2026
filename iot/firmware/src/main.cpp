#include <Arduino.h>
#include <ESPmDNS.h>
#include <HardwareSerial.h>
#include <PubSubClient.h>
#include <TinyGPS++.h>
#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <Wire.h>
#include <esp_sntp.h>
#include <esp_system.h>  // esp_read_mac, ESP_MAC_WIFI_STA
#include <freertos/FreeRTOS.h>
#include <freertos/queue.h>
#include <heartRate.h>
#include <stdio.h>
#include <string.h>
#include <strings.h>
#include <sys/time.h>
#include <time.h>

#include "AppShared.h"
#include "BeatTracker.h"
#include "CaCerts.h"
#include "CivilTime.h"
#include "DeviceConfig.h"
#include "TextUtil.h"

using DeviceConfig::Error;
using DeviceConfig::Settings;

namespace Config {
constexpr int SDA_PIN = 21;
constexpr int SCL_PIN = 22;
constexpr int GPS_RX_PIN = 18;  // GPS TX -> ESP32 RX
constexpr int GPS_TX_PIN = 19;  // GPS RX -> ESP32 TX
constexpr int BOOT_BUTTON_PIN = 0;  // Nút BOOT có sẵn trên board, nối GND khi nhấn
constexpr uint32_t GPS_BAUD = 9600;
constexpr uint32_t REPORT_MS = 2000;
constexpr uint32_t DIAG_MS = 1000;
constexpr uint32_t SNAPSHOT_MS = 500;
constexpr uint32_t BOOT_HOLD_MS = 3000;
constexpr uint32_t MESSAGE_MAX_AGE_MS = 3000;
// Đồng hồ coi là có giờ thật khi vượt mốc này (11/2023); trước đó time() đếm từ 1970
constexpr time_t NTP_VALID_EPOCH = 1700000000;
constexpr uint32_t GPS_STALE_MS = 5000;
constexpr uint32_t SENSOR_RETRY_MS = 2000;
constexpr uint32_t SENSOR_POLL_MS = 5;
constexpr uint32_t SENSOR_STALE_MS = 500;
constexpr uint32_t MAX_POLL_GAP_MS = 250;  // FIFO holds 320 ms at 100 Hz.
constexpr uint32_t SAMPLE_PERIOD_MS = 10;  // 400 Hz / averaging 4 = 100 Hz.
constexpr uint32_t FINGER_ON_IR = 20000;
constexpr uint32_t FINGER_OFF_IR = 18000;  // Hysteresis near the threshold.
constexpr uint32_t WARMUP_MS = 1000;
// Stack task mạng (byte). Bản 1.1.0 dùng 6144 cho WiFiClient thường. Bắt tay TLS (mbedTLS) chạy ngay trên task
// gọi connect() và cần nhiều stack hơn hẳn (loopTask của Arduino, nơi các ví dụ WiFiClientSecure chạy, có 8192);
// trang cấu hình cũng dùng String và buffer JSON trên stack. Chọn 10240 để còn dư; lệnh "diag on" in số byte
// stack còn trống thấp nhất để kiểm chứng trên phần cứng.
constexpr uint32_t NETWORK_STACK_BYTES = 10240;
constexpr uint32_t TLS_HANDSHAKE_TIMEOUT_S = 10;
constexpr uint32_t WAIT_LOG_MS = 15000;  // Chu kỳ nhắc lại các lý do đang chờ (thiếu cấu hình, chưa có giờ)
constexpr uint32_t MDNS_QUERY_MS = 2000;
}

namespace Max30102 {
constexpr uint8_t ADDRESS = 0x57;
constexpr uint8_t FIFO_WRITE = 0x04;
constexpr uint8_t FIFO_OVERFLOW = 0x05;
constexpr uint8_t FIFO_READ = 0x06;
constexpr uint8_t FIFO_DATA = 0x07;
constexpr uint8_t FIFO_CONFIG = 0x08;
constexpr uint8_t MODE = 0x09;
constexpr uint8_t SPO2_CONFIG = 0x0A;
constexpr uint8_t RED_CURRENT = 0x0C;
constexpr uint8_t IR_CURRENT = 0x0D;
constexpr uint8_t PART_ID = 0xFF;
constexpr uint8_t EXPECTED_ID = 0x15;
constexpr uint8_t RESET = 0x40;
constexpr uint8_t SHUTDOWN = 0x80;
constexpr uint8_t RED_IR_MODE = 0x03;
constexpr uint8_t AVERAGE_4_NO_ROLLOVER = 0x40;
constexpr uint8_t ADC_4096_RATE_400_PULSE_411 = 0x2F;
constexpr uint8_t LED_CURRENT = 0x24;
}

TinyGPSPlus gps;
HardwareSerial gpsSerial(2);
BeatTracker heartRate;
bool sensorReady = false;
bool hasSample = false;
bool fingerPresent = false;
bool gpsReceived = false;
const char *sensorError = "CHUA KHOI TAO";
uint32_t lastReport = 0;
uint32_t lastTelemetry = 0;
uint32_t lastPoll = 0;
uint32_t lastSensorAttempt = 0;
uint32_t lastSampleReceived = 0;
uint32_t lastGpsReceived = 0;
uint32_t sampleTime = 0;
uint32_t fingerSince = 0;
uint32_t latestIR = 0;
uint32_t fifoRestarts = 0;

struct TelemetryMessage {
  char json[192];
  uint32_t createdAt;
};

char deviceCode[17] = "";
// "devices/" + mã + "/telemetry" + '\0' = 35 ký tự; buffer cố định, không dùng String trong vòng lặp
char telemetryTopic[48] = "";
char statusTopic[48] = "";

// ---------------------------------------------------------------- trạng thái dùng chung giữa 2 core

enum NetMode : uint8_t { MODE_STARTING, MODE_STATION, MODE_PORTAL };
enum TimeSource : uint8_t { TIME_NONE, TIME_GPS, TIME_NTP };

// Trạng thái mạng do task mạng (core 0) ghi, báo cáo (core 1) đọc. Nhiều trường đọc cùng lúc nên dùng
// portMUX để không thấy trạng thái nửa cũ nửa mới; vùng khóa chỉ sao chép biến, không gọi Serial.
struct NetworkStatus {
  uint8_t mode;
  uint8_t portalReason;
  bool wifiConnected;
  bool mqttConnected;
  int8_t rssi;
  int mqttState;  // PubSubClient::state() của lần kết nối gần nhất
  uint32_t ip;
  uint32_t sent;
  uint32_t failed;
  // Cấu hình đang dùng (không có mật khẩu) để báo cáo
  char wifiSsid[DeviceConfig::SSID_MAX + 1];
  char mqttHost[DeviceConfig::HOST_MAX + 1];
  uint16_t mqttPort;
  bool mqttTls;
  char missing[40];  // trường bắt buộc còn trống, rỗng nếu đủ
};
NetworkStatus netStatus = {};
portMUX_TYPE netStatusMux = portMUX_INITIALIZER_UNLOCKED;

SensorSnapshot sensorSnapshot = {};
portMUX_TYPE sensorSnapshotMux = portMUX_INITIALIZER_UNLOCKED;

// Một byte, ghi/đọc nguyên tử trên ESP32
volatile uint8_t portalRequest = PORTAL_NONE;  // core 1 ghi, task mạng đọc
volatile uint8_t timeSource = TIME_NONE;       // callback SNTP và core 1 ghi

QueueHandle_t telemetryQueue = nullptr;
TaskHandle_t networkTaskHandle = nullptr;
WiFiClient plainClient;
WiFiClientSecure secureClient;
PubSubClient mqttClient;

NetworkStatus readNetworkStatus() {
  portENTER_CRITICAL(&netStatusMux);
  const NetworkStatus copy = netStatus;
  portEXIT_CRITICAL(&netStatusMux);
  return copy;
}

// Ghi trạng thái Wi-Fi; mất Wi-Fi thì MQTT cũng coi như mất
void setWifiStatus(bool connected, uint32_t ip, int8_t rssi) {
  portENTER_CRITICAL(&netStatusMux);
  netStatus.wifiConnected = connected;
  netStatus.ip = ip;
  netStatus.rssi = rssi;
  if (!connected) netStatus.mqttConnected = false;
  portEXIT_CRITICAL(&netStatusMux);
}

void setMqttStatus(bool connected, int state) {
  portENTER_CRITICAL(&netStatusMux);
  netStatus.mqttConnected = connected;
  netStatus.mqttState = state;
  portEXIT_CRITICAL(&netStatusMux);
}

void setNetMode(uint8_t mode, uint8_t reason) {
  portENTER_CRITICAL(&netStatusMux);
  netStatus.mode = mode;
  netStatus.portalReason = reason;
  if (mode != MODE_STATION) {
    netStatus.wifiConnected = false;
    netStatus.mqttConnected = false;
  }
  portEXIT_CRITICAL(&netStatusMux);
}

void setActiveSettings(const Settings &s, const char *missing) {
  portENTER_CRITICAL(&netStatusMux);
  memcpy(netStatus.wifiSsid, s.wifiSsid, sizeof(netStatus.wifiSsid));
  memcpy(netStatus.mqttHost, s.mqttHost, sizeof(netStatus.mqttHost));
  netStatus.mqttPort = s.mqttPort;
  netStatus.mqttTls = s.mqttTls;
  DeviceConfig::copyText(netStatus.missing, sizeof(netStatus.missing), missing);
  portEXIT_CRITICAL(&netStatusMux);
}

void countPublish(bool ok) {
  portENTER_CRITICAL(&netStatusMux);
  if (ok) ++netStatus.sent;
  else ++netStatus.failed;
  portEXIT_CRITICAL(&netStatusMux);
}

SensorSnapshot readSensorSnapshot() {
  portENTER_CRITICAL(&sensorSnapshotMux);
  const SensorSnapshot copy = sensorSnapshot;
  portEXIT_CRITICAL(&sensorSnapshotMux);
  return copy;
}

bool clockValid() { return time(nullptr) > Config::NTP_VALID_EPOCH; }

// Gọi từ task SNTP của lwIP mỗi lần đồng bộ thành công
void onSntpSync(struct timeval *) { timeSource = TIME_NTP; }

// ---------------------------------------------------------------- chẩn đoán (lệnh "diag on")

// Chỉ core 1 ghi và đọc, không cần khóa
struct DiagCounters {
  uint32_t beats;      // đỉnh checkForBeat() phát hiện
  uint32_t noFinger;   // bỏ vì chưa đặt ngón tay
  uint32_t warmup;     // bỏ vì đang ổn định 1 giây đầu
  uint32_t baseline;   // nhịp đầu chỉ làm mốc
  uint32_t accepted;
  uint32_t tooEarly;   // khoảng nhịp < 273 ms (> 220 BPM)
  uint32_t tooSlow;    // khoảng nhịp > 1500 ms (< 40 BPM), bắt đầu lại phép đo
  uint32_t expired;    // 3 giây không có nhịp hợp lệ, xóa BPM
  uint32_t irMin;
  uint32_t irMax;
  uint32_t samples;
};
DiagCounters diag = {};
bool diagEnabled = false;
uint32_t lastDiag = 0;

void resetDiag() {
  diag = {};
  diag.irMin = UINT32_MAX;
}

// ---------------------------------------------------------------- MQTT

// Giải thích mã lỗi PubSubClient bằng tiếng Việt không dấu để sửa nhanh
const char *mqttStateText(int state) {
  switch (state) {
    case MQTT_CONNECTION_TIMEOUT: return "het thoi gian cho broker phan hoi";
    case MQTT_CONNECTION_LOST: return "mat ket noi voi broker";
    case MQTT_CONNECT_FAILED:
      return "khong mo duoc ket noi TCP/TLS: sai mqtt_host/cong, tuong lua chan cong, "
             "hoac (demo LAN) laptop va ESP32 khac mang";
    case MQTT_DISCONNECTED: return "chua ket noi";
    case MQTT_CONNECTED: return "da ket noi";
    case MQTT_CONNECT_BAD_PROTOCOL: return "broker khong ho tro MQTT 3.1.1";
    case MQTT_CONNECT_BAD_CLIENT_ID: return "broker tu choi client ID";
    case MQTT_CONNECT_UNAVAILABLE: return "broker tam thoi khong san sang";
    case MQTT_CONNECT_BAD_CREDENTIALS:
      return "sai mat khau MQTT (admin cap lai bang API reset, roi 'config set mqtt_pass')";
    case MQTT_CONNECT_UNAUTHORIZED:
      return "khong co quyen: thiet bi chua duoc admin dang ky, ma thiet bi sai, "
             "thiet bi bi vo hieu hoa (hoac sai mat khau MQTT)";
    default: return "loi khong xac dinh";
  }
}

const char *portalReasonText(uint8_t reason) {
  switch (reason) {
    case PORTAL_NOT_CONFIGURED: return "chua cau hinh Wi-Fi";
    case PORTAL_WIFI_FAILED: return "khong ket noi duoc Wi-Fi da luu";
    case PORTAL_BUTTON: return "giu nut BOOT";
    case PORTAL_SERIAL: return "lenh Serial 'portal'";
    default: return "";
  }
}

void printDeviceCode() {
  Serial.print("[THIET BI] Ma thiet bi: ");
  Serial.print(deviceCode);
  Serial.println(" (admin dung ma nay de dang ky, nguoi dung nhap ma nay de ghep noi)");
}

// Trạng thái riêng của task mạng (core 0), giữ qua các lần chuyển chế độ
struct StationState {
  Settings settings;
  bool mqttConfigured;
  IPAddress mdnsAddress;
  bool mdnsStarted;
  uint32_t lastWaitLog;
  uint32_t lastTimeWaitLog;
};

void configureMqttClient(StationState &st) {
  const Settings &s = st.settings;
  if (s.mqttTls) {
#if defined(HTH_TLS_INSECURE_DEBUG) && HTH_TLS_INSECURE_DEBUG
    // CHỈ để debug với broker dùng chứng chỉ tự ký. Không kiểm tra chứng chỉ = ai cũng giả được broker
    secureClient.setInsecure();
    Serial.println("[TLS] !!! CANH BAO: BAN DEBUG, KHONG KIEM TRA CHUNG CHI BROKER (HTH_TLS_INSECURE_DEBUG) !!!");
    Serial.println("[TLS] !!! Khong dung ban nay cho thiet bi giao nguoi dung. !!!");
#else
    secureClient.setCACert(CaCerts::LETS_ENCRYPT_ROOTS);
#endif
    secureClient.setHandshakeTimeout(Config::TLS_HANDSHAKE_TIMEOUT_S);
    mqttClient.setClient(secureClient);
  } else {
    mqttClient.setClient(plainClient);
  }
  // Tên miền: PubSubClient tự phân giải và WiFiClientSecure dùng chính tên này để kiểm tra chứng chỉ (SNI)
  mqttClient.setServer(s.mqttHost, s.mqttPort);
}

// Phân giải trước để báo lỗi DNS riêng, tách khỏi lỗi TCP/TLS/MQTT
bool resolveBroker(StationState &st) {
  const Settings &s = st.settings;
  if (DeviceConfig::isMdnsHost(s.mqttHost)) {
    if (s.mqttTls) {
      Serial.println("[mDNS] Ten .local chi dung cho demo LAN khong TLS; dat IP hoac tat TLS (config set mqtt_tls off).");
      return false;
    }
    if (static_cast<uint32_t>(st.mdnsAddress) != 0) return true;
    if (!st.mdnsStarted) st.mdnsStarted = MDNS.begin(deviceCode);
    char name[DeviceConfig::HOST_MAX + 1];
    DeviceConfig::copyText(name, sizeof(name), s.mqttHost);
    name[strlen(name) - 6] = '\0';  // bỏ ".local"
    const IPAddress address = MDNS.queryHost(name, Config::MDNS_QUERY_MS);
    if (static_cast<uint32_t>(address) == 0) {
      Serial.print("[mDNS] Khong tim thay ");
      Serial.print(s.mqttHost);
      Serial.println(" trong mang; dat thang IP laptop: config set mqtt_host <IP>.");
      return false;
    }
    st.mdnsAddress = address;
    mqttClient.setServer(address, s.mqttPort);
    Serial.print("[mDNS] ");
    Serial.print(s.mqttHost);
    Serial.print(" -> ");
    Serial.println(address);
    return true;
  }
  IPAddress address;
  if (!WiFi.hostByName(s.mqttHost, address)) {
    Serial.print("[DNS] Khong phan giai duoc ten mien ");
    Serial.print(s.mqttHost);
    Serial.println(": kiem tra ban ghi DNS, hotspot co Internet khong, hoac sai mqtt_host.");
    return false;
  }
  return true;
}

void printTlsFailure() {
  char text[96] = "";
  const int code = secureClient.lastError(text, sizeof(text));
  Serial.print("[TLS] Ket noi/bat tay TLS that bai, ma mbedTLS ");
  Serial.print(code);
  if (text[0]) {
    Serial.print(" (");
    Serial.print(text);
    Serial.print(")");
  }
  Serial.println(".");
  // -0x2700 = MBEDTLS_ERR_X509_CERT_VERIFY_FAILED
  if (code == -0x2700) {
    Serial.println("[TLS] Chung chi broker khong duoc tin cay: mqtt_host phai dung ten tren chung chi "
                   "(mqtt.<ten-mien>), chung chi phai do Let's Encrypt cap, gio thiet bi phai dung.");
  } else {
    Serial.println("[TLS] Kiem tra: cong 8883 da mo tren VPS, Mosquitto co listener TLS, mqtt_port/mqtt_tls dung "
                   "(demo LAN thi tat TLS, cong 1883).");
  }
}

// Gọi khi chuyển sang cổng cấu hình: báo offline giống Last Will rồi ngắt hẳn Wi-Fi trạm
void leaveStation() {
  if (mqttClient.connected()) {
    mqttClient.publish(statusTopic, "{\"status\":\"offline\"}", true);
    mqttClient.disconnect();
  }
  WiFi.disconnect(true);
  setWifiStatus(false, 0, 0);
}

// Vòng lặp chế độ trạm (kết nối Wi-Fi + MQTT). Trả lý do khi cần chuyển sang cổng cấu hình.
PortalReason runStation(StationState &st) {
  const Settings &s = st.settings;
  setNetMode(MODE_STATION, PORTAL_NONE);
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.setSleep(false);  // Tắt tiết kiệm điện Wi-Fi: giảm trễ khi gửi mỗi 2 giây
  configureMqttClient(st);

  char onlinePayload[64];
  snprintf(onlinePayload, sizeof(onlinePayload), "{\"status\":\"online\",\"firmware\":\"%s\"}",
           NetworkConfig::FIRMWARE_VERSION);

  uint32_t lastWifiAttempt = 0;
  uint32_t lastMqttAttempt = 0;
  uint32_t lastHeartbeat = 0;
  bool wifiAttempted = false;
  bool mqttAttempted = false;
  bool wifiWasConnected = false;
  bool mqttWasConnected = false;
  bool everConnected = false;
  uint8_t wifiAttempts = 0;
  for (;;) {
    const uint8_t request = portalRequest;
    if (request != PORTAL_NONE) {
      portalRequest = PORTAL_NONE;
      leaveStation();
      return static_cast<PortalReason>(request);
    }
    const uint32_t now = millis();
    if (WiFi.status() != WL_CONNECTED) {
      if (wifiWasConnected) {
        wifiWasConnected = mqttWasConnected = false;
        setWifiStatus(false, 0, 0);
        Serial.println("[WiFi] Mat ket noi; dang thu lai.");
      }
      if (!wifiAttempted || now - lastWifiAttempt >= NetworkConfig::WIFI_RETRY_MS) {
        // Chưa vào được Wi-Fi lần nào từ lúc bật: sau WIFI_MAX_ATTEMPTS lần thì mở cổng cấu hình.
        // Đã từng vào được (đang chạy thì ra khỏi vùng phủ sóng) thì thử lại mãi, không chặn việc gửi dữ liệu.
        if (!everConnected && wifiAttempts >= NetworkConfig::WIFI_MAX_ATTEMPTS) {
          Serial.print("[WiFi] Khong ket noi duoc \"");
          Serial.print(s.wifiSsid);
          Serial.println("\" sau nhieu lan thu; mo cong cau hinh.");
          leaveStation();
          return PORTAL_WIFI_FAILED;
        }
        wifiAttempted = true;
        lastWifiAttempt = now;
        ++wifiAttempts;
        Serial.print("[WiFi] Dang ket noi \"");
        Serial.print(s.wifiSsid);
        Serial.print("\"");
        if (!everConnected) {
          Serial.print(" (lan ");
          Serial.print(wifiAttempts);
          Serial.print("/");
          Serial.print(NetworkConfig::WIFI_MAX_ATTEMPTS);
          Serial.print(")");
        }
        Serial.println("...");
        WiFi.begin(s.wifiSsid, s.wifiPass[0] ? s.wifiPass : nullptr);
      }
      mqttAttempted = false;
    } else {
      if (!wifiWasConnected) {
        wifiWasConnected = everConnected = true;
        wifiAttempts = 0;
        const IPAddress ip = WiFi.localIP();
        const int8_t rssi = WiFi.RSSI();
        setWifiStatus(true, static_cast<uint32_t>(ip), rssi);
        Serial.print("[WiFi] Da ket noi ");
        Serial.print(WiFi.SSID());
        Serial.print(" | IP: ");
        Serial.print(ip);
        Serial.print(" | RSSI: ");
        Serial.print(rssi);
        Serial.println(" dBm");
        // Gọi lại mỗi lần có Wi-Fi: SNTP chạy nền, không chặn task
        configTime(0, 0, NetworkConfig::NTP_SERVER_1, NetworkConfig::NTP_SERVER_2);
      }

      if (!st.mqttConfigured) {
        if (now - st.lastWaitLog >= Config::WAIT_LOG_MS || st.lastWaitLog == 0) {
          st.lastWaitLog = now | 1;
          Serial.println("[MQTT] Chua ket noi broker: thieu cau hinh (xem 'config show'). Admin dang ky thiet bi, "
                         "roi 'config set mqtt_pass <mat khau>' va 'reboot'.");
        }
      } else if (!mqttClient.connected()) {
        if (mqttWasConnected) {
          mqttWasConnected = false;
          setMqttStatus(false, mqttClient.state());
          Serial.print("[MQTT] Mat ket noi broker, state=");
          Serial.println(mqttClient.state());
        }
        if (!mqttAttempted || now - lastMqttAttempt >= NetworkConfig::MQTT_RETRY_MS) {
          mqttAttempted = true;
          lastMqttAttempt = now;
          if (s.mqttTls && !clockValid()) {
            // Không bắt tay TLS khi giờ sai: kiểm tra thời hạn chứng chỉ cần giờ thật
            if (now - st.lastTimeWaitLog >= Config::WAIT_LOG_MS || st.lastTimeWaitLog == 0) {
              st.lastTimeWaitLog = now | 1;
              Serial.println("[TLS] Chua ket noi: cho gio dung (NTP qua Internet, hoac GPS da dinh vi) "
                             "truoc khi bat tay TLS.");
            }
          } else if (resolveBroker(st)) {
            // Last Will: broker tự phát "offline" (retain) khi thiết bị mất kết nối quá keepalive
            const bool connected = mqttClient.connect(deviceCode, deviceCode, s.mqttPass, statusTopic, 1, true,
                                                      "{\"status\":\"offline\"}");
            setMqttStatus(connected, mqttClient.state());
            if (connected) {
              mqttWasConnected = true;
              Serial.print("[MQTT] Da ket noi broker ");
              Serial.print(s.mqttHost);
              Serial.print(":");
              Serial.print(s.mqttPort);
              Serial.println(s.mqttTls ? " (TLS)" : " (khong TLS)");
              // Retain để backend khởi động sau vẫn thấy thiết bị đang online
              if (!mqttClient.publish(statusTopic, onlinePayload, true)) {
                Serial.println("[MQTT] Gui trang thai online that bai.");
              }
              lastHeartbeat = millis();
            } else {
              const int state = mqttClient.state();
              if (s.mqttTls && state == MQTT_CONNECT_FAILED) {
                printTlsFailure();
              } else {
                Serial.print("[MQTT] Ket noi that bai, state=");
                Serial.print(state);
                Serial.print(": ");
                Serial.println(mqttStateText(state));
              }
              // mDNS: IP laptop có thể đã đổi, lần sau phân giải lại
              st.mdnsAddress = IPAddress();
            }
          }
        }
      }

      if (mqttClient.connected()) {
        mqttClient.loop();
        if (millis() - lastHeartbeat >= NetworkConfig::HEARTBEAT_INTERVAL_MS) {
          lastHeartbeat = millis();
          // Không retain: chỉ báo "vẫn sống", bản tin cũ không có ý nghĩa với người đăng ký sau
          if (!mqttClient.publish(statusTopic, "{\"status\":\"heartbeat\"}", false)) {
            Serial.println("[MQTT] Gui heartbeat that bai.");
          }
          // Làm mới RSSI cho báo cáo; connected = true nên không đụng trạng thái MQTT
          setWifiStatus(true, static_cast<uint32_t>(WiFi.localIP()), WiFi.RSSI());
        }
        TelemetryMessage message;
        if (xQueueReceive(telemetryQueue, &message, 0) == pdTRUE &&
            millis() - message.createdAt <= Config::MESSAGE_MAX_AGE_MS) {
          const bool ok = mqttClient.publish(telemetryTopic, message.json);
          countPublish(ok);
          if (ok) {
            Serial.print("[MQTT] ");
            Serial.println(message.json);
          } else {
            Serial.println("[MQTT] Gui that bai; se thu lai voi mau moi.");
          }
        }
      }
    }
    vTaskDelay(pdMS_TO_TICKS(20));
  }
}

void runPortal(PortalReason reason) {
  setNetMode(MODE_PORTAL, reason);
  Serial.print("[CONG CAU HINH] Mo cong cau hinh: ");
  Serial.println(portalReasonText(reason));
  // Chỉ tự quay lại thử Wi-Fi khi mở vì lỗi Wi-Fi (hotspot có thể chỉ đang tắt tạm)
  Portal::begin(reason, reason == PORTAL_WIFI_FAILED);
  while (Portal::loop()) vTaskDelay(pdMS_TO_TICKS(5));
  Portal::end();
}

// Task mạng: chạy trên core 0 để kết nối/bắt tay TLS (có thể mất vài giây) và trang cấu hình không chặn
// vòng đọc FIFO 100 Hz của MAX30102 trong loop() ở core 1.
void networkTask(void *) {
  // Wi-Fi do ConfigStore quản lý: không để thư viện Wi-Fi tự lưu SSID/mật khẩu vào vùng NVS riêng của nó
  WiFi.persistent(false);
  StationState st = {};
  uint8_t fromNvs = 0;
  uint8_t invalid = 0;
  st.settings = ConfigStore::load(&fromNvs, &invalid);
  if (invalid) {
    Serial.println("[CAU HINH] Co gia tri luu trong NVS khong hop le, dung mac dinh bien dich cho truong do "
                   "(xem 'config show').");
  }
  char missing[40];
  const bool complete = DeviceConfig::listMissing(st.settings, missing, sizeof(missing));
  st.mqttConfigured = st.settings.mqttHost[0] && st.settings.mqttPass[0];
  setActiveSettings(st.settings, complete ? "" : missing);

  if (!mqttClient.setBufferSize(NetworkConfig::MQTT_BUFFER_SIZE)) {
    Serial.println("[MQTT] Khong du bo nho cho goi tin.");
  }
  mqttClient.setKeepAlive(NetworkConfig::MQTT_KEEPALIVE_S);
  // TLS: đọc/ghi qua mạng 4G chậm hơn LAN, để 5 giây thay vì 2
  mqttClient.setSocketTimeout(st.settings.mqttTls ? 5 : 2);

  PortalReason next = st.settings.wifiSsid[0] ? PORTAL_NONE : PORTAL_NOT_CONFIGURED;
  for (;;) {
    if (next == PORTAL_NONE) {
      const uint8_t request = portalRequest;
      portalRequest = PORTAL_NONE;
      next = static_cast<PortalReason>(request);
    }
    if (next != PORTAL_NONE) {
      runPortal(next);
      // Chỉ về đây khi cổng cấu hình hết thời gian chờ (lưu cấu hình thì thiết bị đã khởi động lại)
      next = PORTAL_NONE;
      continue;
    }
    next = runStation(st);
  }
}

// ---------------------------------------------------------------- telemetry (core 1)

// Chạy trên core 1: chỉ dựng bản tin rồi ghi đè vào hàng đợi 1 phần tử, không chờ mạng.
void publishTelemetryIfReady() {
  if (!telemetryQueue) return;
  const uint32_t now = millis();
  const bool uartFresh = gpsReceived && now - lastGpsReceived < Config::GPS_STALE_MS;
  // Vị trí chỉ cần tọa độ còn mới; ngày giờ GPS chỉ dùng cho timestamp khi chưa có NTP
  const bool gpsFresh = uartFresh &&
      gps.location.isValid() && gps.location.age() < Config::GPS_STALE_MS;
  const bool gpsTimeFresh = uartFresh &&
      gps.date.isValid() && gps.date.age() < Config::GPS_STALE_MS &&
      gps.time.isValid() && gps.time.age() < Config::GPS_STALE_MS &&
      gps.date.year() >= 2024;
  const bool bpmReady = sensorReady && fingerPresent && hasSample &&
      now - lastSampleReceived < Config::SENSOR_STALE_MS &&
      heartRate.count() > 0;
  // Gửi cả khi thiếu một trong hai để lộ trình không đứt khi ngón tay trượt khỏi cảm biến.
  // Bản tin đang chờ trong hàng đợi vẫn tự hết hạn sau MESSAGE_MAX_AGE_MS.
  if (!gpsFresh && !bpmReady) return;

  char timestamp[24] = "";
  const time_t epoch = time(nullptr);
  if (epoch > Config::NTP_VALID_EPOCH) {
    struct tm utc;
    gmtime_r(&epoch, &utc);
    strftime(timestamp, sizeof(timestamp), "%Y-%m-%dT%H:%M:%SZ", &utc);
  } else if (gpsTimeFresh) {
    snprintf(timestamp, sizeof(timestamp), "%04u-%02u-%02uT%02u:%02u:%02uZ",
             static_cast<unsigned>(gps.date.year()) % 10000u,
             static_cast<unsigned>(gps.date.month()) % 100u,
             static_cast<unsigned>(gps.date.day()) % 100u,
             static_cast<unsigned>(gps.time.hour()) % 100u,
             static_cast<unsigned>(gps.time.minute()) % 100u,
             static_cast<unsigned>(gps.time.second()) % 100u);
  }

  char bpm[16] = "null";
  if (bpmReady) snprintf(bpm, sizeof(bpm), "%.1f", heartRate.average());
  char latitude[20] = "null";
  char longitude[20] = "null";
  if (gpsFresh) {
    snprintf(latitude, sizeof(latitude), "%.6f", gps.location.lat());
    snprintf(longitude, sizeof(longitude), "%.6f", gps.location.lng());
  }

  TelemetryMessage message = {};
  message.createdAt = now;
  // Không có NTP lẫn giờ GPS: bỏ hẳn trường timestamp, backend dùng giờ nhận
  const int length = timestamp[0]
      ? snprintf(message.json, sizeof(message.json),
                 "{\"timestamp\":\"%s\",\"avg_bpm\":%s,\"latitude\":%s,\"longitude\":%s}",
                 timestamp, bpm, latitude, longitude)
      : snprintf(message.json, sizeof(message.json),
                 "{\"avg_bpm\":%s,\"latitude\":%s,\"longitude\":%s}",
                 bpm, latitude, longitude);
  if (length < 0 || static_cast<size_t>(length) >= sizeof(message.json)) {
    Serial.println("[MQTT] JSON vuot kich thuoc bo dem.");
    return;
  }
  xQueueOverwrite(telemetryQueue, &message);
}

// Chưa có NTP mà GPS có ngày giờ mới: đặt đồng hồ hệ thống theo GPS để TLS và timestamp có giờ đúng.
// NTP đồng bộ sau đó sẽ ghi đè.
void syncClockFromGps() {
  if (timeSource != TIME_NONE || clockValid()) return;
  const uint32_t now = millis();
  if (!gpsReceived || now - lastGpsReceived >= Config::GPS_STALE_MS) return;
  if (!gps.date.isValid() || !gps.time.isValid() || gps.date.year() < 2024 ||
      gps.date.age() >= Config::GPS_STALE_MS || gps.time.age() >= Config::GPS_STALE_MS) {
    return;
  }
  const int64_t epoch = utcToEpoch(gps.date.year(), gps.date.month(), gps.date.day(),
                                   gps.time.hour(), gps.time.minute(), gps.time.second());
  if (epoch <= Config::NTP_VALID_EPOCH) return;
  struct timeval tv;
  tv.tv_sec = static_cast<time_t>(epoch + gps.time.age() / 1000);
  tv.tv_usec = 0;
  if (settimeofday(&tv, nullptr) == 0) {
    timeSource = TIME_GPS;
    Serial.println("[GIO] Chua co NTP: dat dong ho theo gio GPS.");
  }
}

void serviceGps() {
  // Bound the work so an abnormal UART stream cannot starve the sensor.
  for (size_t n = 0; n < 256 && gpsSerial.available() > 0; ++n) {
    gps.encode(gpsSerial.read());
    lastGpsReceived = millis();
    gpsReceived = true;
  }
}

// ---------------------------------------------------------------- MAX30102 (không đổi so với 1.1.0)

bool writeRegister(uint8_t reg, uint8_t value) {
  Wire.beginTransmission(Max30102::ADDRESS);
  Wire.write(reg);
  Wire.write(value);
  return Wire.endTransmission() == 0;
}

bool readRegisters(uint8_t reg, uint8_t *data, uint8_t size) {
  Wire.beginTransmission(Max30102::ADDRESS);
  Wire.write(reg);
  if (Wire.endTransmission(false) != 0) return false;
  if (Wire.requestFrom(Max30102::ADDRESS, size) != size) {
    while (Wire.available()) Wire.read();
    return false;
  }
  for (uint8_t i = 0; i < size; ++i) data[i] = Wire.read();
  return true;
}

void resetMeasurement() {
  heartRate.reset();
  hasSample = fingerPresent = false;
  latestIR = sampleTime = fingerSince = 0;
}

void sensorFailed(const char *reason) {
  sensorReady = false;
  sensorError = reason;
  lastSensorAttempt = millis();
  resetMeasurement();
  Serial.print("[MAX30102] ");
  Serial.println(reason);
}

bool clearFifo() {
  return writeRegister(Max30102::FIFO_WRITE, 0) &&
         writeRegister(Max30102::FIFO_OVERFLOW, 0) &&
         writeRegister(Max30102::FIFO_READ, 0);
}

bool startSensor() {
  uint8_t value = 0;
  if (!readRegisters(Max30102::PART_ID, &value, 1) ||
      value != Max30102::EXPECTED_ID) return false;
  if (!writeRegister(Max30102::MODE, Max30102::RESET)) return false;
  const uint32_t resetStarted = millis();
  do {
    serviceGps();
    if (!readRegisters(Max30102::MODE, &value, 1)) return false;
    if (!(value & Max30102::RESET)) break;
    if (millis() - resetStarted >= 100) return false;
    delay(1);
  } while (true);

  // Stop conversions while setting up and clearing the FIFO.
  if (!writeRegister(Max30102::MODE, Max30102::SHUTDOWN | Max30102::RED_IR_MODE)) return false;
  const uint8_t settings[][2] = {
      {Max30102::FIFO_CONFIG, Max30102::AVERAGE_4_NO_ROLLOVER},
      {Max30102::SPO2_CONFIG, Max30102::ADC_4096_RATE_400_PULSE_411},
      {Max30102::RED_CURRENT, Max30102::LED_CURRENT},
      {Max30102::IR_CURRENT, Max30102::LED_CURRENT},
  };
  for (const auto &setting : settings) {
    if (!writeRegister(setting[0], setting[1]) ||
        !readRegisters(setting[0], &value, 1) || value != setting[1]) return false;
  }
  if (!clearFifo() || !writeRegister(Max30102::MODE, Max30102::RED_IR_MODE) ||
      !readRegisters(Max30102::MODE, &value, 1) ||
      value != Max30102::RED_IR_MODE) return false;

  resetMeasurement();
  lastSampleReceived = lastPoll = millis();
  sensorReady = true;
  sensorError = "";
  Serial.println("[OK] MAX30102: 100 mau FIFO/giay, cho dat ngon tay.");
  return true;
}

void processSample(uint32_t ir) {
  sampleTime += Config::SAMPLE_PERIOD_MS;
  latestIR = ir;
  hasSample = true;
  ++diag.samples;
  if (ir < diag.irMin) diag.irMin = ir;
  if (ir > diag.irMax) diag.irMax = ir;
  // SparkFun's DC estimator accepts 16 bits; scale the 18-bit ADC input.
  // Feed EVERY sample, including no-finger samples, to keep its filter current.
  const bool beat = checkForBeat(static_cast<int32_t>(ir >> 2));
  if (beat) ++diag.beats;
  const bool present = fingerPresent ? ir >= Config::FINGER_OFF_IR
                                     : ir >= Config::FINGER_ON_IR;
  if (present != fingerPresent) {
    fingerPresent = present;
    fingerSince = sampleTime;
    heartRate.reset();
  }
  if (!fingerPresent) {
    if (beat) ++diag.noFinger;
    return;
  }
  if (sampleTime - fingerSince < Config::WARMUP_MS) {
    if (beat) ++diag.warmup;
    return;
  }

  const uint8_t before = heartRate.count();
  heartRate.expire(sampleTime);
  if (before && !heartRate.count()) ++diag.expired;
  if (!beat) return;
  const bool accepted = heartRate.onBeat(sampleTime);
  switch (heartRate.lastOutcome()) {
    case BeatTracker::ACCEPTED: ++diag.accepted; break;
    case BeatTracker::BASELINE: ++diag.baseline; break;
    case BeatTracker::TOO_EARLY: ++diag.tooEarly; break;
    case BeatTracker::TOO_SLOW: ++diag.tooSlow; break;
    default: break;
  }
  if (accepted) {
    Serial.print("[NHIP TIM] ");
    Serial.print(heartRate.latest(), 1);
    Serial.print(" BPM | TB: ");
    Serial.print(heartRate.average(), 1);
    Serial.print(" | So gia tri: ");
    Serial.println(heartRate.count());
  }
}

void serviceSensor() {
  const uint32_t now = millis();
  if (!sensorReady) {
    if (now - lastSensorAttempt >= Config::SENSOR_RETRY_MS) {
      lastSensorAttempt = now;
      if (!startSensor()) sensorFailed("LOI KET NOI / KHOI TAO; thu lai sau 2 giay");
    }
    return;
  }
  const uint32_t gap = now - lastPoll;
  if (gap < Config::SENSOR_POLL_MS) return;
  lastPoll = now;

  uint8_t pointers[3];
  if (!readRegisters(Max30102::FIFO_WRITE, pointers, sizeof(pointers))) {
    sensorFailed("LOI I2C khi doc trang thai FIFO");
    return;
  }
  const uint8_t pending = (pointers[0] - pointers[2]) & 0x1F;
  if ((pointers[1] & 0x1F) != 0 || pending >= 31 || gap >= Config::MAX_POLL_GAP_MS) {
    // A discontinuity invalidates BPM and the sample clock. Restart cleanly.
    ++fifoRestarts;
    Serial.println("[MAX30102] Gian doan / day FIFO; bat dau lai phep do.");
    if (!startSensor()) sensorFailed("LOI khoi dong lai sau gian doan FIFO");
    return;
  }

  for (uint8_t i = 0; i < pending; ++i) {
    uint8_t bytes[6];  // One complete Red + IR sample; read advances FIFO.
    if (!readRegisters(Max30102::FIFO_DATA, bytes, sizeof(bytes))) {
      sensorFailed("LOI I2C khi doc mau; huy phep do hien tai");
      return;
    }
    const uint32_t ir = ((uint32_t(bytes[3]) << 16) |
                         (uint32_t(bytes[4]) << 8) | bytes[5]) & 0x03FFFF;
    lastSampleReceived = millis();
    processSample(ir);
    serviceGps();
  }
  if (millis() - lastSampleReceived >= Config::SENSOR_STALE_MS) {
    sensorFailed("KHONG CO MAU MOI; kiem tra cam bien / nguon");
  }
}

void updateSensorSnapshot() {
  const uint32_t now = millis();
  const bool uartFresh = gpsReceived && now - lastGpsReceived < Config::GPS_STALE_MS;
  SensorSnapshot snapshot;
  snapshot.sensorReady = sensorReady;
  snapshot.fingerPresent = sensorReady && fingerPresent;
  snapshot.gpsUart = uartFresh;
  snapshot.gpsFix = uartFresh && gps.location.isValid() && gps.location.age() < Config::GPS_STALE_MS;
  snapshot.satellites = gps.satellites.isValid() ? static_cast<uint8_t>(gps.satellites.value()) : 0;
  portENTER_CRITICAL(&sensorSnapshotMux);
  sensorSnapshot = snapshot;
  portEXIT_CRITICAL(&sensorSnapshotMux);
}

// ---------------------------------------------------------------- báo cáo Serial

void reportSystem() {
  const uint32_t now = millis();
  Serial.println("\n========== BAO CAO HE THONG ==========");
  Serial.println("--- MAX30102 ---");
  if (!sensorReady) {
    Serial.print("  Trang thai: ");
    Serial.println(sensorError);
  } else if (!hasSample) {
    Serial.println("  Trang thai: CHO MAU MOI");
  } else {
    Serial.print("  IR raw: ");
    Serial.println(latestIR);  // Reporting never consumes another FIFO sample.
    if (!fingerPresent) {
      Serial.println("  Trang thai: CHUA DAT NGON TAY");
    } else if (heartRate.count() == 0) {
      Serial.println("  Trang thai: DANG ON DINH / CHUA CO NHIP HOP LE");
    } else {
      Serial.print("  BPM trung binh: ");
      Serial.println(heartRate.average(), 1);
    }
  }
  Serial.print("  So lan khoi dong lai do gian doan FIFO: ");
  Serial.println(fifoRestarts);

  Serial.println("--- GPS NEO-M8N ---");
  Serial.print("  Ky tu NMEA: ");
  Serial.print(gps.charsProcessed());
  Serial.print(" | Cau sai checksum: ");
  Serial.println(gps.failedChecksum());
  const bool uartFresh = gpsReceived && now - lastGpsReceived < Config::GPS_STALE_MS;
  if (!gpsReceived) Serial.println("  UART: CHUA NHAN DU LIEU");
  else if (!uartFresh) Serial.println("  UART: MAT DU LIEU QUA 5 GIAY");
  else Serial.println("  UART: DANG NHAN DU LIEU");

  Serial.print("  So ve tinh: ");
  if (uartFresh && gps.satellites.isValid() && gps.satellites.age() < Config::GPS_STALE_MS) {
    Serial.println(gps.satellites.value());
  } else Serial.println("CHUA CO DU LIEU MOI");

  if (!gps.location.isValid()) {
    Serial.println("  Vi tri: CHUA DINH VI DUOC");
  } else if (!uartFresh || gps.location.age() >= Config::GPS_STALE_MS) {
    Serial.print("  Vi tri: DU LIEU CU, tuoi (ms): ");
    Serial.println(gps.location.age());
  } else {
    Serial.print("  Lat: ");
    Serial.print(gps.location.lat(), 6);
    Serial.print(" | Lng: ");
    Serial.println(gps.location.lng(), 6);
  }

  Serial.println("--- MANG ---");
  Serial.print("  ");
  printDeviceCode();
  const NetworkStatus net = readNetworkStatus();
  if (net.mode == MODE_PORTAL) {
    Serial.print("  Che do: CONG CAU HINH (Wi-Fi HTH-Setup-");
    Serial.print(deviceCode + strlen(deviceCode) - 4);
    Serial.print(", mo http://192.168.4.1) | Ly do: ");
    Serial.println(portalReasonText(net.portalReason));
  } else if (net.mode == MODE_STATION) {
    Serial.print("  Wi-Fi \"");
    Serial.print(net.wifiSsid);
    if (net.wifiConnected) {
      Serial.print("\": DA KET NOI | IP: ");
      Serial.print(IPAddress(net.ip));
      Serial.print(" | RSSI: ");
      Serial.print(net.rssi);
      Serial.println(" dBm");
    } else {
      Serial.println("\": DANG THU KET NOI");
    }
    Serial.print("  Broker: ");
    Serial.print(net.mqttHost[0] ? net.mqttHost : "(chua dat)");
    Serial.print(":");
    Serial.print(net.mqttPort);
    Serial.println(net.mqttTls ? " (TLS)" : " (khong TLS)");
    if (net.missing[0]) {
      Serial.print("  Chua cau hinh, thieu: ");
      Serial.print(net.missing);
      Serial.println(" (go 'help')");
    }
    if (net.mqttConnected) {
      Serial.println("  MQTT: DA KET NOI");
    } else {
      Serial.print("  MQTT: CHUA KET NOI, ma loi gan nhat: ");
      Serial.print(net.mqttState);
      Serial.print(" (");
      Serial.print(mqttStateText(net.mqttState));
      Serial.println(")");
    }
    Serial.print("  Ban tin telemetry: da gui ");
    Serial.print(net.sent);
    Serial.print(" | gui loi ");
    Serial.println(net.failed);
  } else {
    Serial.println("  Che do: DANG KHOI DONG");
  }
  Serial.print("  Gio: ");
  const uint8_t source = timeSource;
  Serial.println(source == TIME_NTP ? "NTP (DA DONG BO)"
                 : source == TIME_GPS ? "THEO GPS (CHUA CO NTP)"
                 : clockValid() ? "DA CO" : "CHUA CO (TLS se cho)");
  Serial.println("=====================================\n");
}

void reportDiag() {
  Serial.print("[DIAG] IR=");
  Serial.print(latestIR);
  if (diag.samples) {
    Serial.print(" min=");
    Serial.print(diag.irMin);
    Serial.print(" max=");
    Serial.print(diag.irMax);
    // SparkFun chỉ nhận đỉnh khi dao động (sau lọc, thang 16 bit = IR/4) trong khoảng 20-1000; số dưới là ước lượng thô
    Serial.print(" dao_dong/4~");
    Serial.print((diag.irMax - diag.irMin) >> 2);
  }
  Serial.print(" mau=");
  Serial.print(diag.samples);
  Serial.print(" | ngon_tay=");
  Serial.print(!sensorReady ? "LOI_CAM_BIEN" : fingerPresent ? "CO" : "KHONG");
  Serial.print(" | dinh=");
  Serial.print(diag.beats);
  Serial.print(" nhan=");
  Serial.print(diag.accepted);
  Serial.print(" loai[moc=");
  Serial.print(diag.baseline);
  Serial.print(" som=");
  Serial.print(diag.tooEarly);
  Serial.print(" cham=");
  Serial.print(diag.tooSlow);
  Serial.print(" khong_ngon=");
  Serial.print(diag.noFinger);
  Serial.print(" on_dinh=");
  Serial.print(diag.warmup);
  Serial.print("] het_han=");
  Serial.print(diag.expired);
  Serial.print(" | BPM=");
  if (heartRate.count()) Serial.print(heartRate.average(), 1);
  else Serial.print("--");
  Serial.print(" | heap=");
  Serial.print(ESP.getFreeHeap());
  Serial.print(" min=");
  Serial.print(ESP.getMinFreeHeap());
  if (networkTaskHandle) {
    Serial.print(" | stack_mang_con=");
    Serial.print(uxTaskGetStackHighWaterMark(networkTaskHandle));
  }
  Serial.println();
  resetDiag();
}

// ---------------------------------------------------------------- lệnh Serial (core 1, không chặn)

LineReader<160> serialLine;

void printHelp() {
  Serial.println("[LENH] Danh sach lenh (go roi Enter):");
  Serial.println("  help                              Hien danh sach nay");
  Serial.println("  config show                       Xem cau hinh (mat khau chi bao da dat/chua dat)");
  Serial.println("  config set wifi <ssid> [mat_khau]  Ten/mat khau co khoang trang thi dat trong \"...\"");
  Serial.println("  config set mqtt_host <ten-mien|IP> Vi du mqtt.example.com hoac 192.168.43.10");
  Serial.println("  config set mqtt_port <1-65535>    8883 (that, TLS) hoac 1883 (demo LAN)");
  Serial.println("  config set mqtt_tls on|off");
  Serial.println("  config set mqtt_pass <mat_khau>   Mat khau MQTT admin nhan khi dang ky thiet bi");
  Serial.println("  config reset                      Xoa cau hinh da luu, ve mac dinh bien dich");
  Serial.println("  portal                            Mo cong cau hinh Wi-Fi HTH-Setup-xxxx");
  Serial.println("  diag on|off                       In IR tho, ngon tay, nhip nhan/loai moi giay");
  Serial.println("  reboot                            Khoi dong lai (ap dung cau hinh moi)");
}

void printConfigLine(const char *name, const char *value, uint8_t fromNvs, uint8_t field) {
  Serial.print("  ");
  Serial.print(name);
  Serial.print(value);
  Serial.println((fromNvs & field) ? "  [NVS]" : "  [mac dinh]");
}

void printConfig() {
  uint8_t fromNvs = 0;
  uint8_t invalid = 0;
  const Settings s = ConfigStore::load(&fromNvs, &invalid);
  char line[DeviceConfig::HOST_MAX + 24];
  Serial.println("[CAU HINH] [NVS] = da luu tren thiet bi, [mac dinh] = hang so bien dich (NetworkConfig.h)");
  snprintf(line, sizeof(line), "\"%s\"", s.wifiSsid);
  printConfigLine("wifi_ssid : ", s.wifiSsid[0] ? line : "(chua dat)", fromNvs, DeviceConfig::WIFI_SSID);
  printConfigLine("wifi_pass : ", s.wifiPass[0] ? "da dat" : "(trong: mang mo)", fromNvs, DeviceConfig::WIFI_PASS);
  printConfigLine("mqtt_host : ", s.mqttHost[0] ? s.mqttHost : "(chua dat)", fromNvs, DeviceConfig::MQTT_HOST);
  snprintf(line, sizeof(line), "%u", static_cast<unsigned>(s.mqttPort));
  printConfigLine("mqtt_port : ", line, fromNvs, DeviceConfig::MQTT_PORT);
  printConfigLine("mqtt_tls  : ", s.mqttTls ? "bat" : "tat", fromNvs, DeviceConfig::MQTT_TLS);
  printConfigLine("mqtt_pass : ", s.mqttPass[0] ? "da dat" : "(chua dat)", fromNvs, DeviceConfig::MQTT_PASS);
  if (invalid) Serial.println("  Canh bao: co gia tri NVS hong, dang dung mac dinh cho truong do.");
  if (s.mqttTls && s.mqttPort == 1883) Serial.println("  Luu y: TLS bat ma cong 1883; may chu that dung 8883.");
  if (!s.mqttTls && s.mqttPort == 8883) Serial.println("  Luu y: TLS tat ma cong 8883; demo LAN dung 1883.");
  Serial.println("  Thiet bi dang chay voi cau hinh luc khoi dong; thay doi co hieu luc sau 'reboot'.");
}

void reportSaved(bool ok) {
  Serial.println(ok ? "[LENH] Da luu. Go 'reboot' de ap dung."
                    : "[LENH] Loi ghi bo nho NVS, thu lai.");
}

void reportInvalid(const char *field, Error error) {
  Serial.print("[LENH] ");
  Serial.print(field);
  Serial.print(" khong hop le: ");
  Serial.println(DeviceConfig::errorText(error));
}

// Không bao giờ in lại dòng lệnh hay mật khẩu
void handleConfigSet(int argc, char *argv[]) {
  const char *key = argv[2];
  if (!strcasecmp(key, "wifi")) {
    if (argc < 4 || argc > 5) {
      Serial.println("[LENH] Cu phap: config set wifi <ssid> [mat_khau]");
      return;
    }
    const char *pass = argc == 5 ? argv[4] : "";
    Error error = DeviceConfig::checkSsid(argv[3]);
    if (error != Error::Ok) return reportInvalid("SSID", error);
    error = DeviceConfig::checkWifiPassword(pass);
    if (error != Error::Ok) return reportInvalid("Mat khau Wi-Fi", error);
    reportSaved(ConfigStore::setWifi(argv[3], pass));
    return;
  }
  if (argc != 4) {
    Serial.println("[LENH] Thieu hoac thua gia tri. Go 'help'.");
    return;
  }
  const char *value = argv[3];
  if (!strcasecmp(key, "mqtt_host")) {
    const Error error = DeviceConfig::checkHost(value);
    if (error != Error::Ok) return reportInvalid("mqtt_host", error);
    reportSaved(ConfigStore::setMqttHost(value));
  } else if (!strcasecmp(key, "mqtt_port")) {
    uint16_t port = 0;
    const Error error = DeviceConfig::parsePort(value, &port);
    if (error != Error::Ok) return reportInvalid("mqtt_port", error);
    reportSaved(ConfigStore::setMqttPort(port));
  } else if (!strcasecmp(key, "mqtt_tls")) {
    bool tls = false;
    if (!DeviceConfig::parseOnOff(value, &tls)) {
      Serial.println("[LENH] mqtt_tls chi nhan on hoac off.");
      return;
    }
    reportSaved(ConfigStore::setMqttTls(tls));
  } else if (!strcasecmp(key, "mqtt_pass")) {
    const Error error = DeviceConfig::checkMqttPassword(value);
    if (error != Error::Ok) return reportInvalid("mqtt_pass", error);
    reportSaved(ConfigStore::setMqttPassword(value));
  } else {
    Serial.println("[LENH] Khong co truong nay. Dung: wifi, mqtt_host, mqtt_port, mqtt_tls, mqtt_pass.");
  }
}

void handleCommand(char *line) {
  char *argv[6];
  const int argc = splitArgs(line, argv, 6);
  if (argc < 0) {
    Serial.println("[LENH] Sai cu phap (thieu dau \" dong hoac qua nhieu tham so). Go 'help'.");
    return;
  }
  if (argc == 0) return;
  const char *cmd = argv[0];
  if (!strcasecmp(cmd, "help") || !strcmp(cmd, "?")) {
    printHelp();
  } else if (!strcasecmp(cmd, "reboot")) {
    Serial.println("[LENH] Khoi dong lai...");
    Serial.flush();
    ESP.restart();
  } else if (!strcasecmp(cmd, "portal")) {
    portalRequest = PORTAL_SERIAL;
    Serial.println("[LENH] Dang mo cong cau hinh...");
  } else if (!strcasecmp(cmd, "diag") && argc == 2) {
    bool on = false;
    if (!DeviceConfig::parseOnOff(argv[1], &on)) {
      Serial.println("[LENH] Cu phap: diag on|off");
      return;
    }
    diagEnabled = on;
    resetDiag();
    lastDiag = millis();
    Serial.println(on ? "[LENH] Bat chan doan, moi giay mot dong [DIAG]." : "[LENH] Tat chan doan.");
  } else if (!strcasecmp(cmd, "config") && argc >= 2) {
    if (!strcasecmp(argv[1], "show") && argc == 2) {
      printConfig();
    } else if (!strcasecmp(argv[1], "reset") && argc == 2) {
      const bool ok = ConfigStore::clearAll();
      Serial.println(ok ? "[LENH] Da xoa cau hinh da luu, ve mac dinh bien dich. Go 'reboot' de ap dung."
                        : "[LENH] Loi xoa NVS.");
    } else if (!strcasecmp(argv[1], "set") && argc >= 3) {
      handleConfigSet(argc, argv);
    } else {
      Serial.println("[LENH] Dung: config show | config set ... | config reset");
    }
  } else {
    Serial.print("[LENH] Khong hieu lenh '");
    Serial.print(cmd);
    Serial.println("'. Go 'help'.");
  }
}

// Đọc tối đa 64 ký tự mỗi lần gọi để không giữ core 1 lâu; dòng dài quá 159 ký tự bị bỏ
void serviceSerial() {
  for (int n = 0; n < 64 && Serial.available() > 0; ++n) {
    const int c = Serial.read();
    if (c < 0) break;
    switch (serialLine.push(static_cast<char>(c))) {
      case LineReader<160>::Line:
        handleCommand(serialLine.line());
        break;
      case LineReader<160>::Overflow:
        Serial.println("[LENH] Dong lenh qua dai (toi da 159 ky tu), da bo qua.");
        break;
      default:
        break;
    }
  }
}

// Giữ nút BOOT 3 giây (sau khi thiết bị đã chạy) để mở cổng cấu hình
void serviceBootButton() {
  static uint32_t pressedSince = 0;
  static bool fired = false;
  if (digitalRead(Config::BOOT_BUTTON_PIN) == LOW) {
    if (!pressedSince) {
      pressedSince = millis() | 1;
    } else if (!fired && millis() - pressedSince >= Config::BOOT_HOLD_MS) {
      fired = true;
      portalRequest = PORTAL_BUTTON;
      Serial.println("[NUT BOOT] Da giu 3 giay: mo cong cau hinh.");
    }
  } else {
    pressedSince = 0;
    fired = false;
  }
}

// ---------------------------------------------------------------- khởi động

// Mã thiết bị theo đúng thứ tự byte của MAC Wi-Fi (như router hiển thị). Không dùng ESP.getEfuseMac()
// với %012llx: giá trị uint64_t lưu ngược thứ tự byte nên in ra ngược với MAC thật.
void initDeviceIdentity() {
  uint8_t mac[6];
  esp_read_mac(mac, ESP_MAC_WIFI_STA);
  snprintf(deviceCode, sizeof(deviceCode), "%s%02x%02x%02x%02x%02x%02x",
           NetworkConfig::DEVICE_CODE_PREFIX, mac[0], mac[1], mac[2], mac[3], mac[4], mac[5]);
  snprintf(telemetryTopic, sizeof(telemetryTopic), "%s%s/%s",
           NetworkConfig::TOPIC_PREFIX, deviceCode, NetworkConfig::TELEMETRY_SUFFIX);
  snprintf(statusTopic, sizeof(statusTopic), "%s%s/%s",
           NetworkConfig::TOPIC_PREFIX, deviceCode, NetworkConfig::STATUS_SUFFIX);
  printDeviceCode();
  char macText[18];
  snprintf(macText, sizeof(macText), "%02X:%02X:%02X:%02X:%02X:%02X",
           mac[0], mac[1], mac[2], mac[3], mac[4], mac[5]);
  Serial.print("[THIET BI] MAC Wi-Fi: ");
  Serial.print(macText);
  Serial.println(" (bo dau ':' va doi chu thuong phai trung phan sau 'hth-')");
}

void startNetwork() {
  ConfigStore::begin();
  sntp_set_time_sync_notification_cb(onSntpSync);
  telemetryQueue = xQueueCreate(1, sizeof(TelemetryMessage));
  if (!telemetryQueue) {
    Serial.println("[MANG] Khong tao duoc tac vu mang.");
  } else if (xTaskCreatePinnedToCore(networkTask, "mqtt", Config::NETWORK_STACK_BYTES, nullptr,
                                     1, &networkTaskHandle, 0) != pdPASS) {
    vQueueDelete(telemetryQueue);
    telemetryQueue = nullptr;
    networkTaskHandle = nullptr;
    Serial.println("[MANG] Khong tao duoc tac vu mang.");
  }
}

void setup() {
  Serial.begin(115200);
  pinMode(Config::BOOT_BUTTON_PIN, INPUT_PULLUP);
  gpsSerial.begin(Config::GPS_BAUD, SERIAL_8N1, Config::GPS_RX_PIN, Config::GPS_TX_PIN);
  Wire.begin(Config::SDA_PIN, Config::SCL_PIN);
  Wire.setClock(100000);
  Wire.setTimeOut(20);
  Serial.print("\nHE THONG MAX30102 + GPS NEO-M8N | firmware ");
  Serial.println(NetworkConfig::FIRMWARE_VERSION);
  initDeviceIdentity();
  Serial.println("[THIET BI] Go 'help' tren Serial de xem lenh cau hinh.");
  resetDiag();
  lastSensorAttempt = millis();
  if (!startSensor()) sensorFailed("LOI KET NOI / KHOI TAO; thu lai sau 2 giay");
  startNetwork();
}

uint32_t lastSnapshot = 0;
uint32_t lastClockCheck = 0;

void loop() {
  serviceGps();
  serviceSensor();
  serviceSerial();
  serviceBootButton();
  const uint32_t now = millis();
  if (now - lastTelemetry >= NetworkConfig::TELEMETRY_INTERVAL_MS) {
    lastTelemetry = now;
    publishTelemetryIfReady();
  }
  if (now - lastSnapshot >= Config::SNAPSHOT_MS) {
    lastSnapshot = now;
    updateSensorSnapshot();
  }
  if (now - lastClockCheck >= 1000) {
    lastClockCheck = now;
    syncClockFromGps();
  }
  if (diagEnabled && now - lastDiag >= Config::DIAG_MS) {
    lastDiag = now;
    reportDiag();
  }
  if (now - lastReport >= Config::REPORT_MS) {
    lastReport = now;
    reportSystem();
  }
}
