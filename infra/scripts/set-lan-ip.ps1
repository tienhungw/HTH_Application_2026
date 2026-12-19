# Chế độ demo LAN: lấy IPv4 của card Wi-Fi thật trên laptop, ghi vào MQTT_PUBLIC_HOST trong .env
# rồi khởi động lại device-service để thông tin trả cho admin khi đăng ký thiết bị dùng IP mới.
#
#   powershell -ExecutionPolicy Bypass -File infra\scripts\set-lan-ip.ps1
#   powershell -ExecutionPolicy Bypass -File infra\scripts\set-lan-ip.ps1 -Ip 192.168.43.10   # tự chọn IP
#   ... -NoRestart     # chỉ sửa .env, không chạy docker compose
#
# Bỏ qua card ảo (vEthernet/WSL/Hyper-V, Docker, VirtualBox, VMware, VPN...). Có nhiều card thì hỏi chọn.
# Sao lưu .env thành .env.bak, chỉ sửa đúng dòng MQTT_PUBLIC_HOST (chưa có thì thêm vào cuối).
param(
    [string]$Ip = "",
    [switch]$NoRestart
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$envFile = Join-Path $root ".env"
if (-not (Test-Path $envFile)) {
    throw "Chua co .env o $root. Tao truoc: copy .env.example .env (xem README)."
}

$virtualPattern = 'vEthernet|WSL|Hyper-V|Docker|VirtualBox|VMware|Virtual|VPN|TAP-|TAP |WireGuard|Tailscale|ZeroTier|Loopback|Bluetooth|Npcap|OpenVPN|Fortinet|Cisco AnyConnect|Radmin|Hamachi'

if (-not $Ip) {
    $candidates = @()
    foreach ($adapter in Get-NetAdapter -Physical | Where-Object { $_.Status -eq "Up" }) {
        if ($adapter.Name -match $virtualPattern -or $adapter.InterfaceDescription -match $virtualPattern) { continue }
        $addresses = Get-NetIPAddress -InterfaceIndex $adapter.ifIndex -AddressFamily IPv4 -ErrorAction SilentlyContinue |
            Where-Object { $_.IPAddress -notlike "169.254.*" -and $_.IPAddress -ne "127.0.0.1" }
        foreach ($address in $addresses) {
            # NdisPhysicalMedium 9 = Native 802.11 (Wi-Fi)
            $isWifi = ($adapter.NdisPhysicalMedium -eq 9) -or ($adapter.InterfaceDescription -match 'Wi-?Fi|Wireless|802\.11|WLAN')
            $candidates += [pscustomobject]@{
                Ip = $address.IPAddress
                Name = $adapter.Name
                Description = $adapter.InterfaceDescription
                Wifi = $isWifi
            }
        }
    }
    $wifi = @($candidates | Where-Object { $_.Wifi })
    if ($wifi.Count -eq 1) {
        $chosen = $wifi[0]
    } elseif ($candidates.Count -eq 0) {
        throw "Khong tim thay card mang that nao dang ket noi. Laptop da vao hotspot chua? Hoac chay lai voi -Ip <IP>."
    } elseif ($candidates.Count -eq 1) {
        $chosen = $candidates[0]
    } else {
        Write-Host "Co nhieu card mang dang ket noi:"
        for ($i = 0; $i -lt $candidates.Count; $i++) {
            $c = $candidates[$i]
            $kind = if ($c.Wifi) { "Wi-Fi" } else { "khac" }
            Write-Host ("  [{0}] {1,-15} {2} ({3}) - {4}" -f ($i + 1), $c.Ip, $c.Name, $kind, $c.Description)
        }
        $answer = Read-Host "Chon so thu tu card cung mang voi ESP32 (thuong la Wi-Fi vao hotspot)"
        $index = 0
        if (-not [int]::TryParse($answer, [ref]$index) -or $index -lt 1 -or $index -gt $candidates.Count) {
            throw "Lua chon khong hop le."
        }
        $chosen = $candidates[$index - 1]
    }
    $Ip = $chosen.Ip
    Write-Host "Card: $($chosen.Name) - $($chosen.Description)"
}

$parsed = $null
if (-not [System.Net.IPAddress]::TryParse($Ip, [ref]$parsed) -or $parsed.AddressFamily -ne 'InterNetwork') {
    throw "IP khong hop le: $Ip"
}

# Đọc/ghi nguyên văn (UTF-8 không BOM), giữ kiểu xuống dòng của file
$text = [System.IO.File]::ReadAllText($envFile)
Copy-Item $envFile "$envFile.bak" -Force
$newline = if ($text -match "`r`n") { "`r`n" } else { "`n" }
if ($text -match '(?m)^MQTT_PUBLIC_HOST=') {
    $text = [regex]::Replace($text, '(?m)^MQTT_PUBLIC_HOST=[^\r\n]*', "MQTT_PUBLIC_HOST=$Ip")
} else {
    if ($text.Length -gt 0 -and -not $text.EndsWith("`n")) { $text += $newline }
    $text += "MQTT_PUBLIC_HOST=$Ip$newline"
}
[System.IO.File]::WriteAllText($envFile, $text, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Da ghi MQTT_PUBLIC_HOST=$Ip vao .env (ban sao luu: .env.bak)"

if ($text -match '(?m)^MQTT_PUBLIC_TLS=true') {
    Write-Warning "MQTT_PUBLIC_TLS=true trong .env: che do demo LAN nen dat MQTT_PUBLIC_TLS=false va MQTT_PUBLIC_PORT=1883."
}

if (-not $NoRestart) {
    Push-Location $root
    try {
        & docker compose up -d device-service
        if ($LASTEXITCODE -ne 0) { Write-Warning "docker compose that bai (Docker Desktop da bat chua?). .env da duoc sua." }
    } finally {
        Pop-Location
    }
}

Write-Host ""
Write-Host "=== Thiet bi ESP32 (lenh Serial, hoac muc Nang cao cua cong cau hinh) ==="
Write-Host "  config set mqtt_host $Ip"
Write-Host "  config set mqtt_port 1883"
Write-Host "  config set mqtt_tls off"
Write-Host "  reboot"
Write-Host ""
Write-Host "=== App dien thoai (cung hotspot) ==="
Write-Host "  API:       http://$Ip/api/v1"
Write-Host "  WebSocket: ws://$Ip/ws/..."
Write-Host ""
Write-Host "Nho mo tuong lua Windows cho cong 1883 (MQTT) va 80 (Nginx), PowerShell quyen Administrator:"
Write-Host '  New-NetFirewallRule -DisplayName "MQTT 1883" -Direction Inbound -Protocol TCP -LocalPort 1883 -Action Allow'
Write-Host '  New-NetFirewallRule -DisplayName "HTTP 80" -Direction Inbound -Protocol TCP -LocalPort 80 -Action Allow'
Write-Host "Hotspot nen dat la mang Private trong Windows."
