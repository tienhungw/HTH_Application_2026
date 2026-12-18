// Cổng cấu hình (config portal): ESP32 phát Wi-Fi "HTH-Setup-<4 hex cuối MAC>", trang web ở http://192.168.4.1.
// Captive DNS trả mọi tên miền về 192.168.4.1 để điện thoại tự bật trang đăng nhập mạng.
// Chạy trên task mạng (core 0); cảm biến và báo cáo Serial ở core 1 vẫn chạy bình thường.
// Chỉ dùng WebServer và DNSServer có sẵn trong core Arduino-ESP32.
//
// Bảo mật: Wi-Fi cài đặt có mật khẩu WPA2 (SETUP_AP_PASSWORD). Mục "Nâng cao" (máy chủ, cổng, TLS, mật khẩu
// MQTT) cần SETUP_PIN, sai 5 lần khóa 5 phút. Không bao giờ gửi mật khẩu đã lưu về trình duyệt.

#include <DNSServer.h>
#include <WebServer.h>
#include <WiFi.h>
#include <esp_system.h>

#include "AppShared.h"
#include "PinGuard.h"
#include "TextUtil.h"

using namespace DeviceConfig;

namespace {

static_assert(sizeof(NetworkConfig::SETUP_AP_PASSWORD) - 1 >= 8 && sizeof(NetworkConfig::SETUP_AP_PASSWORD) - 1 <= 63,
              "SETUP_AP_PASSWORD phai dai 8-63 ky tu (WPA2)");

constexpr uint16_t DNS_PORT = 53;
constexpr uint32_t REBOOT_DELAY_MS = 1500;  // để trình duyệt kịp nhận phản hồi
constexpr uint32_t TOKEN_TTL_MS = 10UL * 60UL * 1000UL;
constexpr int MAX_NETWORKS = 20;

WebServer server(80);
DNSServer dnsServer;
PinGuard pinGuard;
bool routesRegistered = false;
bool running = false;
PortalReason currentReason = PORTAL_NONE;
bool idleRetry = false;
uint32_t idleSince = 0;
bool rebootPending = false;
uint32_t rebootRequestedAt = 0;
char token[33] = "";
uint32_t tokenIssuedAt = 0;

// Lý do mở trang, hiện cho người dùng (trang web dùng UTF-8 nên có dấu)
const char *reasonText(PortalReason reason) {
  switch (reason) {
    case PORTAL_NOT_CONFIGURED: return "Thiết bị chưa được cài Wi-Fi.";
    case PORTAL_WIFI_FAILED: return "Không kết nối được Wi-Fi đã lưu (sai mật khẩu, hotspot tắt hoặc đang ở 5 GHz).";
    case PORTAL_BUTTON: return "Bạn đã giữ nút BOOT để vào trang cài đặt.";
    case PORTAL_SERIAL: return "Mở bằng lệnh qua cáp USB.";
    default: return "";
  }
}

const char *errorTextVi(Error error) {
  switch (error) {
    case Error::Empty: return "không được để trống";
    case Error::TooLong: return "quá dài";
    case Error::TooShort: return "quá ngắn (mật khẩu Wi-Fi cần ít nhất 8 ký tự)";
    case Error::HasScheme: return "không ghi tiền tố như mqtt://, chỉ ghi tên miền hoặc IP";
    case Error::BadChar: return "có ký tự không hợp lệ";
    case Error::OutOfRange: return "phải trong khoảng 1–65535";
    case Error::NotNumber: return "phải là số";
    default: return "không hợp lệ";
  }
}

const char PAGE[] PROGMEM = R"HTML(<!doctype html>
<html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>Cài đặt thiết bị HTH</title>
<style>
body{font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif;margin:0;background:#f4f6f8;color:#1b1f24}
main{max-width:480px;margin:0 auto;padding:16px}h1{font-size:1.3rem;margin:8px 0 16px}h2{font-size:1.1rem;margin:0 0 8px}
.card{background:#fff;border-radius:12px;padding:16px;margin-bottom:12px;box-shadow:0 1px 3px rgba(0,0,0,.12)}
.code{font:600 1.25rem ui-monospace,Consolas,monospace;letter-spacing:.5px;user-select:all;word-break:break-all}
label{display:block;margin:12px 0 4px;font-weight:600}
input,button{width:100%;box-sizing:border-box;padding:12px;font-size:1rem;border-radius:8px;border:1px solid #c5ccd3;background:#fff;color:inherit}
button{background:#0b6bcb;color:#fff;border:0;margin-top:12px;font-weight:600}button:disabled{opacity:.6}
button.sec{background:#e8edf2;color:#1b1f24}button.danger{background:#fff;color:#b42318;border:1px solid #b42318}
.row{display:flex;gap:8px;align-items:center}.row input{width:auto}
.muted{color:#5f6b76;font-size:.9rem;margin:6px 0}.ok{color:#137333}.warn{color:#b42318}
ul{list-style:none;padding:0;margin:8px 0}li{padding:12px;border:1px solid #dde3e8;border-radius:8px;margin-bottom:6px;display:flex;justify-content:space-between;gap:8px;cursor:pointer}
summary{cursor:pointer;font-weight:600}#msg{font-weight:600;min-height:1.2em}
</style></head><body><main>
<h1>Cài đặt thiết bị đo nhịp tim</h1>
<div class="card"><div class="muted">Mã thiết bị — nhập mã này trong app để ghép nối</div>
<div class="code" id="code">…</div><p class="muted" id="sensor"></p><p class="muted" id="why"></p></div>
<div class="card"><h2>Wi-Fi</h2>
<p class="muted">Bật điểm phát sóng (hotspot) trên điện thoại ở băng tần <b>2,4 GHz</b>, rồi chọn tên mạng bên dưới.</p>
<button class="sec" id="scan" type="button">Quét mạng Wi-Fi</button><ul id="nets"></ul>
<form id="wifi"><label for="ssid">Tên mạng (SSID)</label><input id="ssid" maxlength="32" required autocomplete="off" autocapitalize="none">
<label for="pass">Mật khẩu</label><input id="pass" type="password" maxlength="63" autocomplete="off">
<p class="muted">Để trống nếu mạng không có mật khẩu. Giữ nguyên tên mạng đã lưu và để trống thì dùng lại mật khẩu cũ.</p>
<button type="submit">Lưu và khởi động lại</button></form>
<button class="danger" id="forget" type="button">Xóa cấu hình Wi-Fi</button></div>
<div class="card" id="advcard"><details><summary>Nâng cao (dành cho nhóm quản trị)</summary>
<form id="unlock"><label for="pin">Mã PIN</label><input id="pin" type="password" inputmode="numeric" maxlength="16" autocomplete="off">
<button type="submit">Mở khóa</button></form>
<form id="mqtt" hidden><label for="host">Máy chủ MQTT</label><input id="host" maxlength="100" autocapitalize="none" placeholder="mqtt.ten-mien.vn hoặc 192.168.43.10">
<label for="port">Cổng</label><input id="port" type="number" min="1" max="65535">
<div class="row"><input id="tls" type="checkbox"><label for="tls" style="margin:0">Dùng TLS (máy chủ thật: bật, cổng 8883; demo LAN: tắt, cổng 1883)</label></div>
<label for="mpass">Mật khẩu MQTT</label><input id="mpass" type="password" maxlength="64" autocomplete="off">
<p class="muted" id="mhint"></p><button type="submit">Lưu và khởi động lại</button></form></details></div>
<p id="msg" role="status"></p>
</main><script>
const $=i=>document.getElementById(i);let token='';
function say(t,ok){const m=$('msg');m.textContent=t;m.className=ok?'ok':'warn'}
async function post(u,d){const r=await fetch(u,{method:'POST',body:new URLSearchParams(d)});let j={};try{j=await r.json()}catch(e){}if(!r.ok)throw new Error(j.error||('Lỗi '+r.status));return j}
async function status(){try{const s=await(await fetch('/status.json')).json();$('code').textContent=s.code;
$('sensor').textContent='Cảm biến nhịp tim: '+(!s.sensor?'chưa kết nối':(s.finger?'đã đặt ngón tay':'chưa đặt ngón tay'))+' · GPS: '+(s.gps?'đã định vị ('+s.sats+' vệ tinh)':(s.uart?'đang tìm vệ tinh':'chưa có tín hiệu'));
$('why').textContent=s.reason;if(s.ssid&&!$('ssid').value)$('ssid').value=s.ssid;$('advcard').hidden=!s.advanced}catch(e){}}
function show(nets){const ul=$('nets');ul.textContent='';nets.forEach(n=>{const li=document.createElement('li'),a=document.createElement('span'),b=document.createElement('span');
a.textContent=n.ssid;b.className='muted';b.textContent=(n.open?'mở':'có mật khẩu')+' · '+n.rssi+' dBm';li.append(a,b);
li.onclick=()=>{$('ssid').value=n.ssid;$('pass').value='';$('pass').focus()};ul.append(li)})}
async function scan(){$('scan').disabled=true;say('Đang quét…',true);try{for(let i=0;i<20;i++){const j=await(await fetch('/scan')).json();
if(j.done){show(j.nets);say(j.nets.length?'Chọn mạng của bạn.':'Không thấy mạng nào. Kiểm tra hotspot đã bật và ở 2,4 GHz.',j.nets.length>0);return}
await new Promise(r=>setTimeout(r,1000))}say('Quét quá lâu, thử lại.')}catch(e){say('Lỗi khi quét: '+e.message)}finally{$('scan').disabled=false}}
$('scan').onclick=scan;
$('wifi').onsubmit=async e=>{e.preventDefault();try{const j=await post('/wifi',{ssid:$('ssid').value,pass:$('pass').value});$('pass').value='';say(j.message,true)}catch(x){say(x.message)}};
$('forget').onclick=async()=>{if(!confirm('Xóa Wi-Fi đã lưu? Thiết bị sẽ khởi động lại và mở lại trang này.'))return;try{say((await post('/forget',{})).message,true)}catch(x){say(x.message)}};
$('unlock').onsubmit=async e=>{e.preventDefault();try{const j=await post('/adv/unlock',{pin:$('pin').value});token=j.token;$('pin').value='';$('unlock').hidden=true;$('mqtt').hidden=false;
$('host').value=j.host;$('port').value=j.port;$('tls').checked=j.tls;$('mhint').textContent=j.passSet?'Đã đặt mật khẩu. Để trống để giữ nguyên.':'Chưa đặt mật khẩu MQTT.'}catch(x){$('pin').value='';say(x.message)}};
$('mqtt').onsubmit=async e=>{e.preventDefault();try{const j=await post('/adv/save',{token:token,host:$('host').value,port:$('port').value,tls:$('tls').checked?'on':'off',mpass:$('mpass').value});$('mpass').value='';say(j.message,true)}catch(x){say(x.message)}};
status();setInterval(status,3000);
</script></body></html>)HTML";

void sendJson(int code, const String &body) {
  server.sendHeader("Cache-Control", "no-store");
  server.send(code, "application/json; charset=utf-8", body);
}

void sendError(int code, const char *message) {
  char escaped[256];
  writeJsonString(escaped, sizeof(escaped), message);
  sendJson(code, String("{\"error\":") + escaped + "}");
}

void sendMessageAndReboot(const char *message) {
  char escaped[256];
  writeJsonString(escaped, sizeof(escaped), message);
  sendJson(200, String("{\"message\":") + escaped + "}");
  Serial.println("[CONG CAU HINH] Da luu cau hinh; khoi dong lai sau 1,5 giay.");
  rebootPending = true;
  rebootRequestedAt = millis();
}

void handleRoot() {
  server.sendHeader("Cache-Control", "no-store");
  server.send_P(200, "text/html; charset=utf-8", PAGE);
}

// Mọi đường dẫn lạ (kiểm tra captive của Android/iOS/Windows) chuyển về trang chính
void handleNotFound() {
  server.sendHeader("Location", String("http://") + WiFi.softAPIP().toString() + "/", true);
  server.send(302, "text/plain", "");
}

void handleStatus() {
  const SensorSnapshot sensor = readSensorSnapshot();
  const Settings settings = ConfigStore::load();
  char ssid[SSID_MAX * 6 + 3];
  char reason[256];
  writeJsonString(ssid, sizeof(ssid), settings.wifiSsid);
  writeJsonString(reason, sizeof(reason), reasonText(currentReason));
  char body[sizeof(ssid) + sizeof(reason) + 256];
  snprintf(body, sizeof(body),
           "{\"code\":\"%s\",\"firmware\":\"%s\",\"sensor\":%s,\"finger\":%s,\"uart\":%s,\"gps\":%s,"
           "\"sats\":%u,\"ssid\":%s,\"reason\":%s,\"advanced\":%s}",
           deviceCode, NetworkConfig::FIRMWARE_VERSION, sensor.sensorReady ? "true" : "false",
           sensor.fingerPresent ? "true" : "false", sensor.gpsUart ? "true" : "false",
           sensor.gpsFix ? "true" : "false", static_cast<unsigned>(sensor.satellites),
           ssid[0] ? ssid : "\"\"", reason[0] ? reason : "\"\"",
           NetworkConfig::SETUP_PIN[0] ? "true" : "false");
  sendJson(200, body);
}

// Quét bất đồng bộ: trình duyệt hỏi lại mỗi giây tới khi done = true, trang không bị treo khi đang quét.
// ESP32 chỉ có radio 2,4 GHz nên danh sách chỉ gồm mạng 2,4 GHz.
void handleScan() {
  const int16_t count = WiFi.scanComplete();
  if (count == WIFI_SCAN_RUNNING) {
    sendJson(200, "{\"done\":false}");
    return;
  }
  if (count < 0) {
    WiFi.scanNetworks(true, false);
    sendJson(200, "{\"done\":false}");
    return;
  }
  // Mỗi SSID chỉ giữ điểm phát mạnh nhất, sắp xếp theo RSSI giảm dần
  int16_t picked[MAX_NETWORKS];
  int pickedCount = 0;
  for (int16_t i = 0; i < count; ++i) {
    const String ssid = WiFi.SSID(i);
    if (ssid.isEmpty()) continue;
    int existing = -1;
    for (int k = 0; k < pickedCount; ++k) {
      if (WiFi.SSID(picked[k]) == ssid) existing = k;
    }
    if (existing >= 0) {
      if (WiFi.RSSI(i) > WiFi.RSSI(picked[existing])) picked[existing] = i;
    } else if (pickedCount < MAX_NETWORKS) {
      picked[pickedCount++] = i;
    }
  }
  for (int a = 0; a < pickedCount; ++a) {
    for (int b = a + 1; b < pickedCount; ++b) {
      if (WiFi.RSSI(picked[b]) > WiFi.RSSI(picked[a])) {
        const int16_t t = picked[a];
        picked[a] = picked[b];
        picked[b] = t;
      }
    }
  }
  String body;
  body.reserve(1536);
  body += "{\"done\":true,\"nets\":[";
  for (int k = 0; k < pickedCount; ++k) {
    char ssid[SSID_MAX * 6 + 3];
    if (!writeJsonString(ssid, sizeof(ssid), WiFi.SSID(picked[k]).c_str())) continue;
    char item[sizeof(ssid) + 48];
    snprintf(item, sizeof(item), "%s{\"ssid\":%s,\"rssi\":%d,\"open\":%s}", k ? "," : "", ssid,
             static_cast<int>(WiFi.RSSI(picked[k])),
             WiFi.encryptionType(picked[k]) == WIFI_AUTH_OPEN ? "true" : "false");
    body += item;
  }
  body += "]}";
  WiFi.scanDelete();
  sendJson(200, body);
}

void handleWifi() {
  const String ssid = server.arg("ssid");
  const String pass = server.arg("pass");
  Error error = checkSsid(ssid.c_str());
  if (error != Error::Ok) {
    sendError(400, (String("Tên mạng ") + errorTextVi(error)).c_str());
    return;
  }
  error = checkWifiPassword(pass.c_str());
  if (error != Error::Ok) {
    sendError(400, (String("Mật khẩu Wi-Fi ") + errorTextVi(error)).c_str());
    return;
  }
  // Ô mật khẩu trống + vẫn mạng cũ = giữ mật khẩu đã lưu; mạng khác + trống = mạng mở
  const Settings current = ConfigStore::load();
  const bool keepPassword = pass.isEmpty() && ssid == current.wifiSsid;
  if (!ConfigStore::setWifi(ssid.c_str(), keepPassword ? nullptr : pass.c_str())) {
    sendError(500, "Không ghi được bộ nhớ thiết bị, thử lại.");
    return;
  }
  Serial.print("[CONG CAU HINH] Da luu Wi-Fi \"");
  Serial.print(ssid);
  Serial.println("\".");
  sendMessageAndReboot("Đã lưu. Thiết bị khởi động lại và kết nối Wi-Fi; bạn có thể ngắt kết nối khỏi mạng cài đặt.");
}

void handleForget() {
  if (!ConfigStore::clearWifi()) {
    sendError(500, "Không ghi được bộ nhớ thiết bị, thử lại.");
    return;
  }
  Serial.println("[CONG CAU HINH] Da xoa cau hinh Wi-Fi.");
  sendMessageAndReboot("Đã xóa Wi-Fi. Thiết bị khởi động lại và mở lại mạng cài đặt.");
}

bool tokenValid(const String &candidate) {
  return token[0] && millis() - tokenIssuedAt < TOKEN_TTL_MS && constantTimeEquals(candidate.c_str(), token);
}

void handleUnlock() {
  if (!NetworkConfig::SETUP_PIN[0]) {
    sendError(403, "Mục Nâng cao đã bị tắt trên thiết bị này.");
    return;
  }
  const uint32_t now = millis();
  switch (pinGuard.attempt(server.arg("pin").c_str(), NetworkConfig::SETUP_PIN, now)) {
    case PinGuard::Accepted:
      break;
    case PinGuard::Rejected: {
      char message[80];
      snprintf(message, sizeof(message), "Sai mã PIN (còn %u lần thử).",
               static_cast<unsigned>(PinGuard::MAX_FAILURES - pinGuard.failures()));
      Serial.println("[CONG CAU HINH] Nhap sai PIN muc Nang cao.");
      sendError(403, message);
      return;
    }
    case PinGuard::Locked: {
      char message[96];
      const uint32_t minutes = (pinGuard.remainingMs(now) + 59999) / 60000;
      snprintf(message, sizeof(message), "Sai PIN quá %u lần. Thử lại sau %lu phút.",
               static_cast<unsigned>(PinGuard::MAX_FAILURES), static_cast<unsigned long>(minutes));
      Serial.println("[CONG CAU HINH] Muc Nang cao dang bi khoa do sai PIN nhieu lan.");
      sendError(429, message);
      return;
    }
  }
  for (int i = 0; i < 4; ++i) snprintf(token + i * 8, 9, "%08lx", static_cast<unsigned long>(esp_random()));
  tokenIssuedAt = now;
  const Settings settings = ConfigStore::load();
  char host[HOST_MAX * 6 + 3];
  writeJsonString(host, sizeof(host), settings.mqttHost);
  char body[sizeof(host) + 128];
  // Không bao giờ trả mật khẩu MQTT, chỉ cho biết đã đặt hay chưa
  snprintf(body, sizeof(body), "{\"token\":\"%s\",\"host\":%s,\"port\":%u,\"tls\":%s,\"passSet\":%s}", token,
           host[0] ? host : "\"\"", static_cast<unsigned>(settings.mqttPort), settings.mqttTls ? "true" : "false",
           settings.mqttPass[0] ? "true" : "false");
  sendJson(200, body);
}

void handleAdvancedSave() {
  if (!tokenValid(server.arg("token"))) {
    sendError(403, "Phiên đã hết hạn, nhập lại mã PIN.");
    return;
  }
  const String host = server.arg("host");
  const String mqttPass = server.arg("mpass");
  bool tls = false;
  uint16_t port = 0;
  Error error = checkHost(host.c_str());
  if (error != Error::Ok) {
    sendError(400, (String("Máy chủ ") + errorTextVi(error)).c_str());
    return;
  }
  error = parsePort(server.arg("port").c_str(), &port);
  if (error != Error::Ok) {
    sendError(400, (String("Cổng ") + errorTextVi(error)).c_str());
    return;
  }
  if (!parseOnOff(server.arg("tls").c_str(), &tls)) {
    sendError(400, "Giá trị TLS không hợp lệ.");
    return;
  }
  error = checkMqttPassword(mqttPass.c_str());
  if (error != Error::Ok) {
    sendError(400, (String("Mật khẩu MQTT ") + errorTextVi(error)).c_str());
    return;
  }
  // Mật khẩu để trống = giữ giá trị cũ
  const bool ok = ConfigStore::setMqttHost(host.c_str()) && ConfigStore::setMqttPort(port) &&
                  ConfigStore::setMqttTls(tls) && (mqttPass.isEmpty() || ConfigStore::setMqttPassword(mqttPass.c_str()));
  if (!ok) {
    sendError(500, "Không ghi được bộ nhớ thiết bị, thử lại.");
    return;
  }
  token[0] = '\0';
  Serial.print("[CONG CAU HINH] Da luu may chu MQTT ");
  Serial.print(host);
  Serial.print(":");
  Serial.print(port);
  Serial.println(tls ? " (TLS)" : " (khong TLS)");
  sendMessageAndReboot("Đã lưu cấu hình máy chủ. Thiết bị khởi động lại.");
}

void registerRoutes() {
  if (routesRegistered) return;
  routesRegistered = true;
  server.on("/", HTTP_GET, handleRoot);
  server.on("/status.json", HTTP_GET, handleStatus);
  server.on("/scan", HTTP_GET, handleScan);
  server.on("/wifi", HTTP_POST, handleWifi);
  server.on("/forget", HTTP_POST, handleForget);
  server.on("/adv/unlock", HTTP_POST, handleUnlock);
  server.on("/adv/save", HTTP_POST, handleAdvancedSave);
  server.onNotFound(handleNotFound);
}

}  // namespace

namespace Portal {

void begin(PortalReason reason, bool retryWhenIdle) {
  currentReason = reason;
  idleRetry = retryWhenIdle;
  idleSince = millis();
  rebootPending = false;
  token[0] = '\0';

  char apName[24];
  snprintf(apName, sizeof(apName), "HTH-Setup-%s", deviceCode + strlen(deviceCode) - 4);
  // AP + STA: STA cần để quét mạng
  WiFi.mode(WIFI_AP_STA);
  if (!WiFi.softAP(apName, NetworkConfig::SETUP_AP_PASSWORD)) {
    Serial.println("[CONG CAU HINH] Khong phat duoc Wi-Fi cai dat.");
  }
  dnsServer.setErrorReplyCode(DNSReplyCode::NoError);
  dnsServer.start(DNS_PORT, "*", WiFi.softAPIP());
  registerRoutes();
  server.begin();
  running = true;

  Serial.println("[CONG CAU HINH] ==============================================");
  Serial.print("[CONG CAU HINH] Ket noi Wi-Fi \"");
  Serial.print(apName);
  Serial.println("\" (mat khau SETUP_AP_PASSWORD in tren nhan),");
  Serial.print("[CONG CAU HINH] roi mo http://");
  Serial.print(WiFi.softAPIP());
  Serial.println(" (dien thoai thuong tu bat trang).");
  if (retryWhenIdle) {
    Serial.print("[CONG CAU HINH] Khong ai ket noi trong ");
    Serial.print(NetworkConfig::PORTAL_IDLE_RETRY_MS / 60000);
    Serial.println(" phut thi tu thu lai Wi-Fi da luu.");
  }
  Serial.println("[CONG CAU HINH] ==============================================");
}

bool loop() {
  dnsServer.processNextRequest();
  server.handleClient();
  const uint32_t now = millis();
  if (rebootPending && now - rebootRequestedAt >= REBOOT_DELAY_MS) {
    ESP.restart();
  }
  if (WiFi.softAPgetStationNum() > 0) idleSince = now;
  if (idleRetry && !rebootPending && now - idleSince >= NetworkConfig::PORTAL_IDLE_RETRY_MS) {
    Serial.println("[CONG CAU HINH] Khong co ai ket noi; dong trang cai dat va thu lai Wi-Fi da luu.");
    return false;
  }
  return true;
}

void end() {
  if (!running) return;
  running = false;
  server.stop();
  dnsServer.stop();
  WiFi.scanDelete();
  WiFi.softAPdisconnect(true);
}

}  // namespace Portal
