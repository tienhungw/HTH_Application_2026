# Build APK release cho dien thoai that (demo LAN / hotspot) bang mot lenh:
#   1. Lấy IPv4 của card Wi-Fi thật (laptop đang bắt hotspot điện thoại).
#   2. Ghi IP vào frontend/mobile/.env (EXPO_PUBLIC_API_URL / EXPO_PUBLIC_WS_URL) và MQTT_PUBLIC_HOST (set-lan-ip.ps1).
#   3. Kiểm tra RAM / ổ đĩa trước khi build, build Gradle chế độ ít tốn bộ nhớ (1 worker, không daemon, chỉ arm64-v8a).
#   4. Kiểm tra IP thật sự nằm trong APK, chép APK ra apk\VataS-<ngày>-<ip>.apk.
#   5. Luôn trả frontend/mobile/.env về như cũ (10.0.2.2 cho máy ảo), kể cả khi build lỗi.
#
#   powershell -ExecutionPolicy Bypass -File infra\scripts\build-apk.ps1
#   ... -Ip 10.145.139.157   # tự chọn IP
#   ... -StopDocker          # dừng Docker trong lúc build cho đỡ RAM, xong bật lại
#   ... -Full                # build lại cả phần native (lần đầu, hoặc sau khi thêm/đổi thư viện native)
#   ... -DryRun              # chỉ lấy IP + kiểm tra, không sửa gì, không build
#   ... -Yes                 # không hỏi xác nhận khi máy thiếu RAM
param(
    [string]$Ip = "",
    [switch]$StopDocker,
    [switch]$Full,
    [switch]$DryRun,
    [switch]$Yes
)

$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$mobile = Join-Path $root "frontend\mobile"
$android = Join-Path $mobile "android"
$mobileEnv = Join-Path $mobile ".env"
$apkOut = Join-Path $android "app\build\outputs\apk\release\app-release.apk"
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Confirm-Continue([string]$message) {
    if ($Yes) { return }
    $answer = Read-Host "$message Van tiep tuc? (y/N)"
    if ($answer -notmatch '^(y|yes|c|co)$') { throw "Da huy." }
}

# ---------- 1. Lấy IP ----------
if (-not $Ip) {
    $virtualPattern = 'vEthernet|WSL|Hyper-V|Docker|VirtualBox|VMware|Virtual|VPN|TAP-|TAP |WireGuard|Tailscale|ZeroTier|Loopback|Bluetooth|Npcap|OpenVPN|Fortinet|Cisco AnyConnect|Radmin|Hamachi'
    $candidates = @()
    foreach ($adapter in Get-NetAdapter -Physical | Where-Object { $_.Status -eq "Up" }) {
        if ($adapter.Name -match $virtualPattern -or $adapter.InterfaceDescription -match $virtualPattern) { continue }
        $isWifi = ($adapter.NdisPhysicalMedium -eq 9) -or ($adapter.InterfaceDescription -match 'Wi-?Fi|Wireless|802\.11|WLAN')
        Get-NetIPAddress -InterfaceIndex $adapter.ifIndex -AddressFamily IPv4 -ErrorAction SilentlyContinue |
            Where-Object { $_.IPAddress -notlike "169.254.*" -and $_.IPAddress -ne "127.0.0.1" } |
            ForEach-Object {
                $candidates += [pscustomobject]@{ Ip = $_.IPAddress; Name = $adapter.Name; Description = $adapter.InterfaceDescription; Wifi = $isWifi }
            }
    }
    $wifi = @($candidates | Where-Object { $_.Wifi })
    if ($wifi.Count -eq 1) {
        $chosen = $wifi[0]
    } elseif ($candidates.Count -eq 0) {
        throw "Khong tim thay card mang that nao dang ket noi. Laptop da bat vao hotspot chua? Hoac chay lai voi -Ip <IP>."
    } elseif ($candidates.Count -eq 1) {
        $chosen = $candidates[0]
    } else {
        Write-Host "Co nhieu card mang dang ket noi:"
        for ($i = 0; $i -lt $candidates.Count; $i++) {
            $c = $candidates[$i]
            $kind = if ($c.Wifi) { "Wi-Fi" } else { "khac" }
            Write-Host ("  [{0}] {1,-15} {2} ({3}) - {4}" -f ($i + 1), $c.Ip, $c.Name, $kind, $c.Description)
        }
        $answer = Read-Host "Chon card cung mang voi dien thoai (thuong la Wi-Fi vao hotspot)"
        $index = 0
        if (-not [int]::TryParse($answer, [ref]$index) -or $index -lt 1 -or $index -gt $candidates.Count) { throw "Lua chon khong hop le." }
        $chosen = $candidates[$index - 1]
    }
    $Ip = $chosen.Ip
    Write-Host "Card mang: $($chosen.Name) - $($chosen.Description)"
}
$parsed = $null
if (-not [System.Net.IPAddress]::TryParse($Ip, [ref]$parsed) -or $parsed.AddressFamily -ne 'InterNetwork') { throw "IP khong hop le: $Ip" }
$ssid = (netsh wlan show interfaces) -match '^\s*SSID\s*:' | Select-Object -First 1
Write-Host "IP may tinh: $Ip   $($ssid -replace '^\s*', '')"

# ---------- 2. Kiểm tra tài nguyên ----------
$freeRamGb = [math]::Round((Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory / 1MB, 1)
$freeCGb = [math]::Round((Get-PSDrive C).Free / 1GB, 1)
$freeBuildGb = [math]::Round((Get-PSDrive (Split-Path $root -Qualifier).TrimEnd(':')).Free / 1GB, 1)
$emulator = Get-Process -Name "qemu-system-*" -ErrorAction SilentlyContinue
$metro = Get-NetTCPConnection -LocalPort 8082 -State Listen -ErrorAction SilentlyContinue
$dockerUp = [bool](Get-Process -Name "com.docker.backend" -ErrorAction SilentlyContinue)
Write-Host "RAM trong: $freeRamGb GB | O C: trong $freeCGb GB | O build trong $freeBuildGb GB"
Write-Host ("May ao Android: {0} | Metro 8082: {1} | Docker: {2}" -f $(if ($emulator) { "DANG CHAY" } else { "tat" }), $(if ($metro) { "DANG CHAY" } else { "tat" }), $(if ($dockerUp) { "dang chay" } else { "tat" }))

if ($freeCGb -lt 3) { throw "O C: chi con $freeCGb GB (cache Gradle nam o C:). Don dep cho con it nhat 3 GB roi chay lai." }
if ($freeBuildGb -lt 5) { throw "O chua du an chi con $freeBuildGb GB, can it nhat 5 GB." }
$warnings = @()
if ($emulator) { $warnings += "may ao Android dang chay" }
if ($metro) { $warnings += "Metro dang chay" }
if ($dockerUp -and -not $StopDocker) { $warnings += "Docker dang chay (them -StopDocker de tam dung)" }
if ($freeRamGb -lt 4) {
    $msg = "RAM trong chi con $freeRamGb GB"
    if ($warnings.Count) { $msg += "; " + ($warnings -join ", ") }
    Write-Warning "$msg. Build co the het bo nho va lam treo may. Nen dong may ao/Metro truoc."
    if (-not $DryRun) { Confirm-Continue "" }
}

if ($DryRun) {
    Write-Host ""
    Write-Host "[DryRun] Se ghi vao frontend/mobile/.env: EXPO_PUBLIC_API_URL=http://$Ip , EXPO_PUBLIC_WS_URL=ws://$Ip"
    Write-Host ("[DryRun] Kieu build: {0}" -f $(if ($Full -or -not (Test-Path $apkOut)) { "day du (native + JS, ~15 phut)" } else { "chi build lai JS (~2-3 phut)" }))
    return
}

# ---------- 3. Sửa .env, build, luôn khôi phục ----------
$originalEnv = [System.IO.File]::ReadAllText($mobileEnv)
Copy-Item $mobileEnv "$mobileEnv.bak-build" -Force
$dockerStopped = $false
$buildOk = $false
try {
    & powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot "set-lan-ip.ps1") -Ip $Ip -NoRestart | Out-Null
    if ($LASTEXITCODE -ne 0) { Write-Warning "Khong cap nhat duoc MQTT_PUBLIC_HOST (bo qua, chi anh huong ESP32)." }

    $text = $originalEnv
    $text = [regex]::Replace($text, '(?m)^EXPO_PUBLIC_API_URL=[^\r\n]*', "EXPO_PUBLIC_API_URL=http://$Ip")
    $text = [regex]::Replace($text, '(?m)^EXPO_PUBLIC_WS_URL=[^\r\n]*', "EXPO_PUBLIC_WS_URL=ws://$Ip")
    if ($text -notmatch "(?m)^EXPO_PUBLIC_API_URL=http://$([regex]::Escape($Ip))\s*$") { throw "Khong tim thay dong EXPO_PUBLIC_API_URL trong frontend/mobile/.env" }
    [System.IO.File]::WriteAllText($mobileEnv, $text, $utf8)

    if ($StopDocker -and $dockerUp) {
        Write-Host "Tam dung Docker (docker compose stop)..."
        Push-Location $root; try { & docker compose stop | Out-Null } finally { Pop-Location }
        $dockerStopped = $true
    }

    # Thư mục tạm trên ổ dự án (ổ C: hay đầy)
    $tmp = Join-Path $android "build\tmp-apk"
    New-Item -ItemType Directory -Force $tmp | Out-Null
    $env:TEMP = $tmp; $env:TMP = $tmp
    $env:NODE_ENV = "production"

    $useFull = $Full -or -not (Test-Path $apkOut)
    $tasks = if ($useFull) { @("app:assembleRelease") } else { @("app:createBundleReleaseJsAndAssets", "--rerun", "app:assembleRelease") }
    $gradleArgs = $tasks + @(
        "-x", "lint", "--no-daemon", "--max-workers=1", "-Dorg.gradle.parallel=false",
        "-Dorg.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=512m -Djava.io.tmpdir=$tmp",
        "-Pkotlin.compiler.execution.strategy=in-process",
        "-PreactNativeArchitectures=arm64-v8a"
    )
    Write-Host ("Build {0}... (co the mat {1})" -f $(if ($useFull) { "day du" } else { "lai JS" }), $(if ($useFull) { "~15 phut" } else { "~2-3 phut" }))
    $started = Get-Date
    Push-Location $android
    try { & .\gradlew.bat @gradleArgs } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { throw "Gradle build that bai (exit $LASTEXITCODE). Xem log o tren." }
    if ((Get-Item $apkOut).LastWriteTime -lt $started) { throw "APK khong duoc tao moi." }

    # ---------- 4. Kiểm tra IP trong APK ----------
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [System.IO.Compression.ZipFile]::OpenRead($apkOut)
    try {
        $entry = $zip.GetEntry("assets/index.android.bundle")
        if (-not $entry) { throw "APK khong co assets/index.android.bundle" }
        $stream = $entry.Open(); $ms = New-Object System.IO.MemoryStream
        try { $stream.CopyTo($ms) } finally { $stream.Dispose() }
        $bundle = [System.Text.Encoding]::GetEncoding(28591).GetString($ms.ToArray())
    } finally { $zip.Dispose() }
    if (-not $bundle.Contains("http://$Ip")) { throw "APK KHONG chua http://$Ip - dung dung APK nay." }
    if ($bundle.Contains("http://10.0.2.2")) { Write-Warning "APK van con http://10.0.2.2 (dia chi may ao)." }

    $destDir = Join-Path $root "apk"
    New-Item -ItemType Directory -Force $destDir | Out-Null
    $dest = Join-Path $destDir ("VataS-{0}-{1}.apk" -f (Get-Date -Format "yyyy-MM-dd-HHmm"), $Ip)
    Copy-Item $apkOut $dest -Force
    $buildOk = $true
} finally {
    [System.IO.File]::WriteAllText($mobileEnv, $originalEnv, $utf8)
    Write-Host "Da tra frontend/mobile/.env ve nhu cu."
    if ($dockerStopped) {
        Write-Host "Bat lai Docker..."
        Push-Location $root
        try {
            & docker compose up -d --no-build
            if ($LASTEXITCODE -ne 0) { Write-Host "Thu lai lan 2 (kafka hay cham lan dau)..."; & docker compose up -d --no-build }
        } finally { Pop-Location }
    } elseif ($dockerUp) {
        Push-Location $root; try { & docker compose up -d --no-build device-service | Out-Null } finally { Pop-Location }
    }
}

if ($buildOk) {
    $sizeMb = [math]::Round((Get-Item $dest).Length / 1MB, 1)
    Write-Host ""
    Write-Host "=== XONG ==="
    Write-Host "APK: $dest ($sizeMb MB)"
    Write-Host "Backend trong APK: http://$Ip"
    Write-Host "Gui APK qua Zalo bang mang nao cung duoc. Khi MO APP: dien thoai va may tinh phai cung mang, va may tinh van co IP $Ip."
    Write-Host "Neu tat/bat lai hotspot ma IP may tinh doi -> chay lai script nay."
}
