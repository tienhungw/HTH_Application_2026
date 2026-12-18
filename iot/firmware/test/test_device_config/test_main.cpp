// Kiểm thử phần cấu hình lúc chạy (DeviceConfig.h), lệnh Serial (TextUtil.h), khóa PIN (PinGuard.h)
// và đổi giờ GPS (CivilTime.h). Chạy trên máy tính: pio test -e native
#include <unity.h>

#include "BeatTracker.h"
#include "CivilTime.h"
#include "DeviceConfig.h"
#include "PinGuard.h"
#include "TextUtil.h"

using namespace DeviceConfig;

void setUp() {}
void tearDown() {}

static Settings defaults() {
  Settings s = {};
  copyText(s.mqttHost, sizeof(s.mqttHost), "mqtt.example.com");
  s.mqttPort = 8883;
  s.mqttTls = true;
  return s;
}

// ---------------------------------------------------------------- kiểm tra giá trị

void host_rejects_empty_scheme_and_bad_chars() {
  TEST_ASSERT_EQUAL(Error::Ok, checkHost("mqtt.example.com"));
  TEST_ASSERT_EQUAL(Error::Ok, checkHost("192.168.43.10"));
  TEST_ASSERT_EQUAL(Error::Ok, checkHost("laptop-nam.local"));
  TEST_ASSERT_EQUAL(Error::Empty, checkHost(""));
  TEST_ASSERT_EQUAL(Error::Empty, checkHost(nullptr));
  TEST_ASSERT_EQUAL(Error::HasScheme, checkHost("mqtt://192.168.43.10"));
  TEST_ASSERT_EQUAL(Error::HasScheme, checkHost("mqtts://mqtt.example.com"));
  TEST_ASSERT_EQUAL(Error::BadChar, checkHost("192.168.43.10:1883"));
  TEST_ASSERT_EQUAL(Error::BadChar, checkHost("mqtt example.com"));
  TEST_ASSERT_EQUAL(Error::BadChar, checkHost("mqtt.example.com/"));
  TEST_ASSERT_EQUAL(Error::BadChar, checkHost(".example.com"));
  char longHost[HOST_MAX + 2];
  memset(longHost, 'a', sizeof(longHost) - 1);
  longHost[sizeof(longHost) - 1] = '\0';
  TEST_ASSERT_EQUAL(Error::TooLong, checkHost(longHost));
}

void port_must_be_1_to_65535() {
  uint16_t port = 0;
  TEST_ASSERT_EQUAL(Error::Ok, parsePort("1883", &port));
  TEST_ASSERT_EQUAL_UINT16(1883, port);
  TEST_ASSERT_EQUAL(Error::Ok, parsePort("1", &port));
  TEST_ASSERT_EQUAL(Error::Ok, parsePort("65535", &port));
  TEST_ASSERT_EQUAL_UINT16(65535, port);
  TEST_ASSERT_EQUAL(Error::OutOfRange, parsePort("0", &port));
  TEST_ASSERT_EQUAL(Error::OutOfRange, parsePort("65536", &port));
  TEST_ASSERT_EQUAL(Error::OutOfRange, parsePort("99999999999", &port));
  TEST_ASSERT_EQUAL(Error::NotNumber, parsePort("-1", &port));
  TEST_ASSERT_EQUAL(Error::NotNumber, parsePort("88 83", &port));
  TEST_ASSERT_EQUAL(Error::Empty, parsePort("", &port));
  TEST_ASSERT_EQUAL_UINT16(65535, port);  // lỗi thì không ghi đè
  TEST_ASSERT_EQUAL(Error::OutOfRange, checkPort(0));
  TEST_ASSERT_EQUAL(Error::OutOfRange, checkPort(70000));
}

void ssid_is_1_to_32_bytes() {
  TEST_ASSERT_EQUAL(Error::Ok, checkSsid("Phone cua Nam"));
  TEST_ASSERT_EQUAL(Error::Ok, checkSsid("12345678901234567890123456789012"));
  TEST_ASSERT_EQUAL(Error::TooLong, checkSsid("123456789012345678901234567890123"));
  TEST_ASSERT_EQUAL(Error::Empty, checkSsid(""));
  // Chữ "ệ" chiếm 3 byte UTF-8: 11 chữ = 33 byte, vượt giới hạn dù chỉ có 11 ký tự
  char ssid[34] = {};
  for (int i = 0; i < 11; ++i) memcpy(ssid + 3 * i, "\xE1\xBB\x87", 3);
  TEST_ASSERT_EQUAL(Error::TooLong, checkSsid(ssid));
  ssid[30] = '\0';  // 10 chữ = 30 byte
  TEST_ASSERT_EQUAL(Error::Ok, checkSsid(ssid));
}

void wifi_password_is_empty_or_8_to_63() {
  TEST_ASSERT_EQUAL(Error::Ok, checkWifiPassword(""));
  TEST_ASSERT_EQUAL(Error::Ok, checkWifiPassword("12345678"));
  TEST_ASSERT_EQUAL(Error::TooShort, checkWifiPassword("1234567"));
  char pass[65];
  memset(pass, 'x', 63);
  pass[63] = '\0';
  TEST_ASSERT_EQUAL(Error::Ok, checkWifiPassword(pass));
  pass[63] = 'x';
  pass[64] = '\0';
  TEST_ASSERT_EQUAL(Error::TooLong, checkWifiPassword(pass));
}

void mqtt_password_rejects_spaces_and_long_values() {
  TEST_ASSERT_EQUAL(Error::Ok, checkMqttPassword(""));
  TEST_ASSERT_EQUAL(Error::Ok, checkMqttPassword("q2Zk0n+u/9Xc3pN7Yb1L4Hs5Tg6Vw8Ra"));
  TEST_ASSERT_EQUAL(Error::BadChar, checkMqttPassword("abc def"));
  char pass[MQTT_PASS_MAX + 2];
  memset(pass, 'a', sizeof(pass) - 1);
  pass[sizeof(pass) - 1] = '\0';
  TEST_ASSERT_EQUAL(Error::TooLong, checkMqttPassword(pass));
}

void on_off_parsing() {
  bool value = false;
  TEST_ASSERT_TRUE(parseOnOff("on", &value));
  TEST_ASSERT_TRUE(value);
  TEST_ASSERT_TRUE(parseOnOff("OFF", &value));
  TEST_ASSERT_FALSE(value);
  TEST_ASSERT_TRUE(parseOnOff("1", &value));
  TEST_ASSERT_TRUE(value);
  TEST_ASSERT_TRUE(parseOnOff("false", &value));
  TEST_ASSERT_FALSE(value);
  TEST_ASSERT_FALSE(parseOnOff("yes", &value));
  TEST_ASSERT_FALSE(parseOnOff("onnnnnnnnnnn", &value));
  TEST_ASSERT_FALSE(parseOnOff(nullptr, &value));
}

void mdns_host_detection() {
  TEST_ASSERT_TRUE(isMdnsHost("laptop.local"));
  TEST_ASSERT_TRUE(isMdnsHost("LAPTOP.LOCAL"));
  TEST_ASSERT_FALSE(isMdnsHost(".local"));
  TEST_ASSERT_FALSE(isMdnsHost("mqtt.example.com"));
  TEST_ASSERT_FALSE(isMdnsHost("local"));
}

// ---------------------------------------------------------------- NVS -> mặc định

void resolve_uses_defaults_when_nvs_empty() {
  Stored stored = {};
  Settings out;
  uint8_t invalid = 0xFF;
  TEST_ASSERT_EQUAL_UINT8(0, resolve(stored, defaults(), &out, &invalid));
  TEST_ASSERT_EQUAL_UINT8(0, invalid);
  TEST_ASSERT_EQUAL_STRING("mqtt.example.com", out.mqttHost);
  TEST_ASSERT_EQUAL_UINT16(8883, out.mqttPort);
  TEST_ASSERT_TRUE(out.mqttTls);
  TEST_ASSERT_EQUAL_STRING("", out.wifiSsid);
}

void resolve_prefers_nvs_values() {
  Stored stored = {};
  stored.present = WIFI_SSID | WIFI_PASS | MQTT_HOST | MQTT_PORT | MQTT_TLS | MQTT_PASS;
  copyText(stored.values.wifiSsid, sizeof(stored.values.wifiSsid), "Hotspot");
  copyText(stored.values.wifiPass, sizeof(stored.values.wifiPass), "12345678");
  copyText(stored.values.mqttHost, sizeof(stored.values.mqttHost), "192.168.43.10");
  stored.values.mqttPort = 1883;
  stored.values.mqttTls = false;
  copyText(stored.values.mqttPass, sizeof(stored.values.mqttPass), "secret");
  Settings out;
  const uint8_t fromNvs = resolve(stored, defaults(), &out, nullptr);
  TEST_ASSERT_EQUAL_UINT8(stored.present, fromNvs);
  TEST_ASSERT_EQUAL_STRING("Hotspot", out.wifiSsid);
  TEST_ASSERT_EQUAL_STRING("192.168.43.10", out.mqttHost);
  TEST_ASSERT_EQUAL_UINT16(1883, out.mqttPort);
  TEST_ASSERT_FALSE(out.mqttTls);
  TEST_ASSERT_EQUAL_STRING("secret", out.mqttPass);
}

void resolve_ignores_corrupt_nvs_values() {
  Stored stored = {};
  stored.present = MQTT_HOST | MQTT_PORT | WIFI_PASS;
  copyText(stored.values.mqttHost, sizeof(stored.values.mqttHost), "mqtt://bad");
  stored.values.mqttPort = 0;
  copyText(stored.values.wifiPass, sizeof(stored.values.wifiPass), "123");
  Settings out;
  uint8_t invalid = 0;
  TEST_ASSERT_EQUAL_UINT8(0, resolve(stored, defaults(), &out, &invalid));
  TEST_ASSERT_EQUAL_UINT8(MQTT_HOST | MQTT_PORT | WIFI_PASS, invalid);
  TEST_ASSERT_EQUAL_STRING("mqtt.example.com", out.mqttHost);
  TEST_ASSERT_EQUAL_UINT16(8883, out.mqttPort);
}

void resolve_keeps_cleared_wifi() {
  // "Xóa Wi-Fi" ghi SSID rỗng vào NVS: không được quay lại SSID biên dịch
  Settings base = defaults();
  copyText(base.wifiSsid, sizeof(base.wifiSsid), "CompiledSsid");
  Stored stored = {};
  stored.present = WIFI_SSID;
  Settings out;
  resolve(stored, base, &out, nullptr);
  TEST_ASSERT_EQUAL_STRING("", out.wifiSsid);
}

void missing_fields_listed() {
  Settings s = defaults();
  char buffer[48];
  TEST_ASSERT_FALSE(listMissing(s, buffer, sizeof(buffer)));
  TEST_ASSERT_EQUAL_STRING("wifi_ssid mqtt_pass", buffer);
  copyText(s.wifiSsid, sizeof(s.wifiSsid), "x");
  copyText(s.mqttPass, sizeof(s.mqttPass), "y");
  TEST_ASSERT_TRUE(listMissing(s, buffer, sizeof(buffer)));
  TEST_ASSERT_EQUAL_STRING("", buffer);
}

void copy_text_truncates_safely() {
  char small[4];
  TEST_ASSERT_FALSE(copyText(small, sizeof(small), "abcdef"));
  TEST_ASSERT_EQUAL_STRING("abc", small);
  TEST_ASSERT_TRUE(copyText(small, sizeof(small), "ab"));
  TEST_ASSERT_EQUAL_STRING("ab", small);
}

// ---------------------------------------------------------------- lệnh Serial

void line_reader_splits_lines_and_drops_overflow() {
  LineReader<8> reader;
  const char *input = "help\r\n";
  int lines = 0;
  for (const char *p = input; *p; ++p) {
    if (reader.push(*p) == LineReader<8>::Line) {
      ++lines;
      TEST_ASSERT_EQUAL_STRING("help", reader.line());
    }
  }
  TEST_ASSERT_EQUAL(1, lines);  // \r\n không tạo thêm dòng rỗng

  bool overflowed = false;
  for (const char *p = "0123456789\n"; *p; ++p) {
    const LineReader<8>::Result r = reader.push(*p);
    TEST_ASSERT_NOT_EQUAL(LineReader<8>::Line, r);
    if (r == LineReader<8>::Overflow) overflowed = true;
  }
  TEST_ASSERT_TRUE(overflowed);
  for (const char *p = "ok\n"; *p; ++p) {
    if (reader.push(*p) == LineReader<8>::Line) TEST_ASSERT_EQUAL_STRING("ok", reader.line());
  }
}

void split_args_handles_quotes() {
  char line[] = "config set wifi \"Phone cua Nam\" \"mat khau 123\"";
  char *argv[6];
  TEST_ASSERT_EQUAL(5, splitArgs(line, argv, 6));
  TEST_ASSERT_EQUAL_STRING("config", argv[0]);
  TEST_ASSERT_EQUAL_STRING("wifi", argv[2]);
  TEST_ASSERT_EQUAL_STRING("Phone cua Nam", argv[3]);
  TEST_ASSERT_EQUAL_STRING("mat khau 123", argv[4]);

  char empty[] = "config set wifi \"Open Net\" \"\"";
  TEST_ASSERT_EQUAL(5, splitArgs(empty, argv, 6));
  TEST_ASSERT_EQUAL_STRING("", argv[4]);

  char spaces[] = "   diag    on  ";
  TEST_ASSERT_EQUAL(2, splitArgs(spaces, argv, 6));
  TEST_ASSERT_EQUAL_STRING("on", argv[1]);

  char unterminated[] = "config set wifi \"abc";
  TEST_ASSERT_EQUAL(-1, splitArgs(unterminated, argv, 6));
  char tooMany[] = "a b c d e f g";
  TEST_ASSERT_EQUAL(-1, splitArgs(tooMany, argv, 6));
}

void json_string_escapes_untrusted_text() {
  char out[64];
  TEST_ASSERT_TRUE(writeJsonString(out, sizeof(out), "Nam's \"phone\"\\") > 0);
  TEST_ASSERT_EQUAL_STRING("\"Nam's \\\"phone\\\"\\\\\"", out);
  writeJsonString(out, sizeof(out), "<script>\n");
  TEST_ASSERT_EQUAL_STRING("\"\\u003cscript\\u003e\\u000a\"", out);
  writeJsonString(out, sizeof(out), "Vi\xE1\xBB\x87t");  // UTF-8 giữ nguyên
  TEST_ASSERT_EQUAL_STRING("\"Vi\xE1\xBB\x87t\"", out);
  char tiny[5];
  TEST_ASSERT_EQUAL(0, writeJsonString(tiny, sizeof(tiny), "abcdef"));
  TEST_ASSERT_EQUAL_STRING("", tiny);
}

// ---------------------------------------------------------------- PIN

void pin_locks_after_five_failures_for_five_minutes() {
  PinGuard guard;
  const uint32_t t0 = 1000;
  for (int i = 0; i < 4; ++i) TEST_ASSERT_EQUAL(PinGuard::Rejected, guard.attempt("000000", "246810", t0));
  TEST_ASSERT_EQUAL(PinGuard::Locked, guard.attempt("000000", "246810", t0));
  // Đang khóa thì PIN đúng cũng bị từ chối
  TEST_ASSERT_EQUAL(PinGuard::Locked, guard.attempt("246810", "246810", t0 + PinGuard::LOCK_MS - 1));
  TEST_ASSERT_EQUAL_UINT32(1, guard.remainingMs(t0 + PinGuard::LOCK_MS - 1));
  TEST_ASSERT_EQUAL(PinGuard::Accepted, guard.attempt("246810", "246810", t0 + PinGuard::LOCK_MS));
  TEST_ASSERT_EQUAL_UINT8(0, guard.failures());
}

void pin_success_resets_counter_and_empty_pin_disables() {
  PinGuard guard;
  for (int i = 0; i < 4; ++i) guard.attempt("1", "246810", 0);
  TEST_ASSERT_EQUAL(PinGuard::Accepted, guard.attempt("246810", "246810", 0));
  TEST_ASSERT_EQUAL(PinGuard::Rejected, guard.attempt("1", "246810", 0));  // đếm lại từ đầu
  PinGuard disabled;
  TEST_ASSERT_EQUAL(PinGuard::Rejected, disabled.attempt("", "", 0));
  TEST_ASSERT_FALSE(constantTimeEquals("24681", "246810"));
  TEST_ASSERT_TRUE(constantTimeEquals("246810", "246810"));
}

void pin_lock_survives_millis_wrap() {
  PinGuard guard;
  const uint32_t t0 = UINT32_MAX - 1000;
  for (int i = 0; i < 5; ++i) guard.attempt("x", "246810", t0);
  TEST_ASSERT_TRUE(guard.locked(t0 + 2000));  // đã quay vòng qua 0
  TEST_ASSERT_FALSE(guard.locked(t0 + PinGuard::LOCK_MS));
}

// ---------------------------------------------------------------- giờ GPS

void utc_to_epoch_matches_known_values() {
  TEST_ASSERT_TRUE(utcToEpoch(1970, 1, 1, 0, 0, 0) == 0);
  TEST_ASSERT_TRUE(utcToEpoch(2023, 11, 14, 22, 13, 20) == 1700000000LL);
  TEST_ASSERT_TRUE(utcToEpoch(2024, 2, 29, 0, 0, 0) == 1709164800LL);  // năm nhuận
  TEST_ASSERT_TRUE(utcToEpoch(2026, 11, 8, 16, 11, 7) == 1794154267LL);
  TEST_ASSERT_TRUE(utcToEpoch(2026, 13, 1, 0, 0, 0) == -1);
  TEST_ASSERT_TRUE(utcToEpoch(1969, 12, 31, 0, 0, 0) == -1);
}

// ---------------------------------------------------------------- BeatTracker chẩn đoán

void beat_outcome_reports_rejection_reason() {
  BeatTracker tracker;
  tracker.onBeat(0);
  TEST_ASSERT_EQUAL(BeatTracker::BASELINE, tracker.lastOutcome());
  tracker.onBeat(100);
  TEST_ASSERT_EQUAL(BeatTracker::TOO_EARLY, tracker.lastOutcome());
  tracker.onBeat(750);
  TEST_ASSERT_EQUAL(BeatTracker::ACCEPTED, tracker.lastOutcome());
  tracker.onBeat(2500);
  TEST_ASSERT_EQUAL(BeatTracker::TOO_SLOW, tracker.lastOutcome());
}

int main() {
  UNITY_BEGIN();
  RUN_TEST(host_rejects_empty_scheme_and_bad_chars);
  RUN_TEST(port_must_be_1_to_65535);
  RUN_TEST(ssid_is_1_to_32_bytes);
  RUN_TEST(wifi_password_is_empty_or_8_to_63);
  RUN_TEST(mqtt_password_rejects_spaces_and_long_values);
  RUN_TEST(on_off_parsing);
  RUN_TEST(mdns_host_detection);
  RUN_TEST(resolve_uses_defaults_when_nvs_empty);
  RUN_TEST(resolve_prefers_nvs_values);
  RUN_TEST(resolve_ignores_corrupt_nvs_values);
  RUN_TEST(resolve_keeps_cleared_wifi);
  RUN_TEST(missing_fields_listed);
  RUN_TEST(copy_text_truncates_safely);
  RUN_TEST(line_reader_splits_lines_and_drops_overflow);
  RUN_TEST(split_args_handles_quotes);
  RUN_TEST(json_string_escapes_untrusted_text);
  RUN_TEST(pin_locks_after_five_failures_for_five_minutes);
  RUN_TEST(pin_success_resets_counter_and_empty_pin_disables);
  RUN_TEST(pin_lock_survives_millis_wrap);
  RUN_TEST(utc_to_epoch_matches_known_values);
  RUN_TEST(beat_outcome_reports_rejection_reason);
  return UNITY_END();
}
