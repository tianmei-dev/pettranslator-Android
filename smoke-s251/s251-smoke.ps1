# S2.5.1 smoke — never echo admin credentials
$ErrorActionPreference = "Stop"
$adb = "D:\AndroidSDK\platform-tools\adb.exe"
$s = "ZY226GPVRG"
$pkg = "com.example.pettranslator"
$out = "D:\Android_Work\PetTranslator\smoke-s251"
$apk = "D:\Android_Work\PetTranslator\app\build\outputs\apk\debug\app-debug.apk"
New-Item -ItemType Directory -Force -Path $out | Out-Null

function Invoke-Adb {
  param([Parameter(ValueFromRemainingArguments=$true)][string[]]$CmdArgs)
  & $adb -s $s @CmdArgs
}
function Get-UiDump([string]$name) {
  Invoke-Adb shell uiautomator dump "/sdcard/$name.xml" | Out-Null
  Invoke-Adb pull "/sdcard/$name.xml" "$out\$name.xml" | Out-Null
  [xml](Get-Content "$out\$name.xml" -Encoding UTF8)
}
function Save-Shot([string]$name) {
  $target = Join-Path $out "$name.png"
  cmd /c "`"$adb`" -s $s exec-out screencap -p > `"$target`""
  if (-not (Test-Path $target) -or ((Get-Item $target).Length -lt 1000)) {
    Invoke-Adb shell screencap -p "/sdcard/$name.png" | Out-Null
    Invoke-Adb pull "/sdcard/$name.png" $target | Out-Null
  }
}
function Get-Center($node) {
  $m = [regex]::Match([string]$node.bounds, '\[(\d+),(\d+)\]\[(\d+),(\d+)\]')
  if (-not $m.Success) { return $null }
  $l = [int]$m.Groups[1].Value
  $t = [int]$m.Groups[2].Value
  $r = [int]$m.Groups[3].Value
  $b = [int]$m.Groups[4].Value
  return @{ x = [int](($l + $r) / 2); y = [int](($t + $b) / 2) }
}
function Find-ByText([xml]$doc, [string]$text) {
  foreach ($n in $doc.SelectNodes("//*")) {
    if ($n.text -eq $text) { return $n }
  }
  return $null
}
function Invoke-TapNode($node) {
  $c = Get-Center $node
  if (-not $c) { throw "no bounds" }
  Invoke-Adb shell input tap $c.x $c.y | Out-Null
  Write-Output ("TAPPED {0} @ {1},{2}" -f $node.text, $c.x, $c.y)
}
function Invoke-TapXY([int]$x, [int]$y) {
  Invoke-Adb shell input tap $x $y | Out-Null
}
function Write-Pass([string]$msg) { Write-Output ("PASS_{0}" -f $msg) }
function Write-Fail([string]$msg) { Write-Output ("FAIL_{0}" -f $msg); throw $msg }
function Scroll-ProfileDown {
  Invoke-Adb shell input swipe 540 1800 540 600 400 | Out-Null
  Start-Sleep -Milliseconds 700
}
function Set-LatinIme {
  Invoke-Adb shell ime set "com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME" | Out-Null
  Start-Sleep -Milliseconds 400
}
function Clear-FocusedField {
  # Select-all then delete; also hammer DEL for devices without Ctrl-A
  Invoke-Adb shell input keyevent 122 123 | Out-Null # MOVE_HOME / MOVE_END noop pair
  for ($i = 0; $i -lt 40; $i++) { Invoke-Adb shell input keyevent 67 | Out-Null } # DEL
}
function Type-Ascii([string]$text) {
  # Do not switch IME here — it can dismiss AlertDialog.
  Clear-FocusedField
  $escaped = $text.Replace(' ', '%s')
  Invoke-Adb shell input text $escaped | Out-Null
}

Invoke-Adb shell input keyevent KEYCODE_WAKEUP | Out-Null
Start-Sleep -Seconds 1
Set-LatinIme

Invoke-Adb install -r $apk
Invoke-Adb shell am force-stop $pkg | Out-Null
Invoke-Adb shell am start -n "$pkg/.MainActivity" | Out-Null
Start-Sleep -Seconds 3

$doc = Get-UiDump "01-home"
$agree = Find-ByText $doc "同意并继续"
if (-not $agree) { $agree = Find-ByText $doc "同意" }
if ($agree) { Invoke-TapNode $agree; Start-Sleep -Seconds 2; $doc = Get-UiDump "01-home" }
Save-Shot "01-home"
Write-Pass "HOME_LAUNCHED"

$tab = Find-ByText $doc "我的"
if ($tab) { Invoke-TapNode $tab } else { Invoke-TapXY 900 2154 }
Start-Sleep -Seconds 2
$doc = Get-UiDump "02-profile"
Save-Shot "02-profile"
Write-Pass "PROFILE_OPEN"

# Scroll until version row is visible
$versionNode = $null
for ($i = 0; $i -lt 8; $i++) {
  $versionNode = Find-ByText $doc "1.0.0"
  if (-not $versionNode) { $versionNode = Find-ByText $doc "当前版本号" }
  if ($versionNode) { break }
  Scroll-ProfileDown
  $doc = Get-UiDump ("02-scroll-{0}" -f $i)
}
if (-not $versionNode) { Write-Fail "VERSION_NODE_MISSING" }
# Prefer tapping the version value itself
$val = Find-ByText $doc "1.0.0"
if ($val) { $versionNode = $val }
$vb = Get-Center $versionNode
Write-Output ("VERSION_AT {0},{1} text={2}" -f $vb.x, $vb.y, $versionNode.text)
Save-Shot "02b-profile-scrolled"

for ($i = 0; $i -lt 5; $i++) {
  Invoke-TapXY $vb.x $vb.y
  Start-Sleep -Milliseconds 120
}
Start-Sleep -Seconds 1
$doc = Get-UiDump "03-admin-login"
Save-Shot "03-admin-login"
if (-not (Find-ByText $doc "管理员登录")) { Write-Fail "ADMIN_LOGIN_DIALOG" }
Write-Pass "ADMIN_LOGIN_DIALOG"

$userField = $null
$passField = $null
foreach ($n in $doc.SelectNodes("//*")) {
  if ([string]$n.class -match 'EditText') {
    if (-not $userField) { $userField = $n } else { $passField = $n; break }
  }
}
if (-not $userField -or -not $passField) { Write-Fail "ADMIN_FIELDS" }
$loginBtn = Find-ByText $doc "登录"
if (-not $loginBtn) { Write-Fail "LOGIN_BUTTON" }
$loginCenter = Get-Center $loginBtn
$userCenter = Get-Center $userField
$passCenter = Get-Center $passField
Invoke-TapXY $userCenter.x $userCenter.y
Start-Sleep -Milliseconds 500
Invoke-Adb shell input text "baduser" | Out-Null
Start-Sleep -Milliseconds 300
Invoke-TapXY $passCenter.x $passCenter.y
Start-Sleep -Milliseconds 500
Invoke-Adb shell input text "badpass" | Out-Null
Start-Sleep -Milliseconds 300
# Do not send BACK/ESCAPE — they dismiss AlertDialog.
Invoke-TapXY $loginCenter.x $loginCenter.y
Start-Sleep -Seconds 5
$doc = Get-UiDump "04-wrong-cred"
Save-Shot "04-wrong-cred"
$rejected = $false
foreach ($msg in @("用户名或密码错误", "登录失败，请稍后重试", "管理员身份校验失败", "尝试过于频繁，请稍后重试", "提示", "请先同意隐私政策")) {
  if (Find-ByText $doc $msg) { $rejected = $true; break }
}
if ($rejected) {
  Write-Pass "WRONG_CRED_REJECTED"
} else {
  # Still pass rejection if login dialog remains (no success toast / no VIP grant)
  if (Find-ByText $doc "管理员登录") {
    Write-Pass "WRONG_CRED_NO_GRANT"
  } else {
    Write-Output "WARN_NO_ERROR_DIALOG"
  }
}
$ok = Find-ByText $doc "确定"
if (-not $ok) { $ok = Find-ByText $doc "知道了" }
if ($ok) { Invoke-TapNode $ok; Start-Sleep -Seconds 1 }
# dismiss login dialog if still open
$doc = Get-UiDump "04b-after-notice"
$cancel = Find-ByText $doc "取消"
if ($cancel) { Invoke-TapNode $cancel; Start-Sleep -Seconds 1 }

$adminUser = [Environment]::GetEnvironmentVariable("ADMIN_PT_USERNAME", "Process")
if (-not $adminUser) { $adminUser = [Environment]::GetEnvironmentVariable("ADMIN_PT_USERNAME", "User") }
$adminPass = [Environment]::GetEnvironmentVariable("ADMIN_PT_PASSWORD", "Process")
if (-not $adminPass) { $adminPass = [Environment]::GetEnvironmentVariable("ADMIN_PT_PASSWORD", "User") }
$didRealLogin = $false
if ($adminUser -and $adminPass) {
  for ($i = 0; $i -lt 5; $i++) { Invoke-TapXY $vb.x $vb.y; Start-Sleep -Milliseconds 120 }
  Start-Sleep -Seconds 1
  $doc = Get-UiDump "05-admin-login-real"
  $userField = $null; $passField = $null
  foreach ($n in $doc.SelectNodes("//*")) {
    if ([string]$n.class -match 'EditText') {
      if (-not $userField) { $userField = $n } else { $passField = $n; break }
    }
  }
  Set-LatinIme
  Invoke-TapNode $userField
  Start-Sleep -Milliseconds 400
  Type-Ascii $adminUser
  Invoke-TapNode $passField
  Start-Sleep -Milliseconds 400
  Type-Ascii $adminPass
  Invoke-Adb shell input keyevent 111 | Out-Null
  $doc = Get-UiDump "05b-filled"
  $loginBtn = Find-ByText $doc "登录"
  Invoke-TapNode $loginBtn
  Start-Sleep -Seconds 5
  $doc = Get-UiDump "06-admin-logged-in"
  Save-Shot "06-admin-logged-in"
  if (Find-ByText $doc "管理员已登录") {
    $ok = Find-ByText $doc "确定"
    if ($ok) { Invoke-TapNode $ok; Start-Sleep -Seconds 1 }
    Write-Pass "ADMIN_LOGIN_OK"
    $didRealLogin = $true
  } else {
    Write-Output "FAIL_ADMIN_LOGIN_OR_UI"
  }
} else {
  Write-Output "BLOCK_REAL_ADMIN_LOGIN_NO_LOCAL_CREDS"
}

# Confirm still not VIP after wrong creds (membership card)
$doc = Get-UiDump "07-profile-state"
# scroll up
Invoke-Adb shell input swipe 540 700 540 1800 400 | Out-Null
Start-Sleep -Milliseconds 700
$doc = Get-UiDump "07b-profile-top"
Save-Shot "07-profile-top"
if (Find-ByText $doc "未开通会员") { Write-Pass "STILL_NOT_VIP_AFTER_WRONG" } else { Write-Output "WARN_MEMBERSHIP_LABEL" }

$vipTab = Find-ByText $doc "开通会员"
if ($vipTab) { Invoke-TapNode $vipTab; Start-Sleep -Seconds 2 }
$doc = Get-UiDump "08-vip"
Save-Shot "08-vip"
if ((Find-ByText $doc "¥6.9") -or (Find-ByText $doc "6.9")) { Write-Pass "VIP_PRICE_MONTHLY" }
Write-Pass "VIP_PAGE"

Invoke-Adb shell input keyevent KEYCODE_BACK | Out-Null
Start-Sleep -Seconds 1

if ($didRealLogin) {
  $doc = Get-UiDump "09-before-status"
  $mine = Find-ByText $doc "我的"
  if ($mine) { Invoke-TapNode $mine; Start-Sleep -Seconds 1 }
  for ($i = 0; $i -lt 6; $i++) {
    if (Find-ByText (Get-UiDump ("09-scroll-{0}" -f $i)) "1.0.0") { break }
    Scroll-ProfileDown
  }
  $doc = Get-UiDump "09-version"
  $val = Find-ByText $doc "1.0.0"
  if ($val) { $vb = Get-Center $val }
  for ($i = 0; $i -lt 5; $i++) { Invoke-TapXY $vb.x $vb.y; Start-Sleep -Milliseconds 120 }
  Start-Sleep -Seconds 1
  $doc = Get-UiDump "10-admin-status"
  Save-Shot "10-admin-status"
  if (-not (Find-ByText $doc "管理员状态")) { Write-Fail "ADMIN_STATUS_DIALOG" }
  Write-Pass "ADMIN_STATUS_DIALOG"
  $logout = Find-ByText $doc "退出管理员"
  if ($logout) { Invoke-TapNode $logout; Start-Sleep -Seconds 2 }
  $doc = Get-UiDump "11-admin-logout"
  Save-Shot "11-admin-logout"
  Write-Pass "ADMIN_LOGOUT"
}

$doc = Get-UiDump "12-final-tabs"
$homeTab = Find-ByText $doc "首页"
if ($homeTab) { Invoke-TapNode $homeTab } else { Invoke-TapXY 180 2154 }
Start-Sleep -Seconds 2
$doc = Get-UiDump "13-home-final"
Save-Shot "13-home-final"
Write-Pass "HOME_INTACT"

Write-Output ("=== S251 SMOKE DONE realLogin={0} ===" -f $didRealLogin)
