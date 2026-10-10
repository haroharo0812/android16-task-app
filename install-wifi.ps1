<#
.SYNOPSIS
  同じ Wi-Fi にあるタブレットへ、ワイヤレスデバッグでアプリを入れる。

.EXAMPLE
  # 初回だけ: タブレットの「ペア設定コードによるデバイスのペア設定」に出る IP:ポート と 6 桁コード
  .\install-wifi.ps1 -Pair 192.168.1.23:37019 -Code 123456 -Connect 192.168.1.23:41234

  # 2 回目以降: ワイヤレスデバッグ画面の「IP アドレスとポート」だけ
  .\install-wifi.ps1 -Connect 192.168.1.23:41234

  # ビルドし直してから入れる
  .\install-wifi.ps1 -Connect 192.168.1.23:41234 -Build
#>
param(
    [string]$Pair,
    [string]$Code,
    [Parameter(Mandatory = $true)][string]$Connect,
    [switch]$Build
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$adb = Join-Path $sdk 'platform-tools\adb.exe'
$apk = Join-Path $root 'app\build\outputs\apk\debug\app-debug.apk'

if ($Build -or -not (Test-Path $apk)) {
    if (-not $env:JAVA_HOME) { $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr' }
    & (Join-Path $root 'gradlew.bat') -p $root assembleDebug --console=plain
    if ($LASTEXITCODE -ne 0) { throw 'ビルドに失敗しました。' }
}

if ($Pair) {
    if (-not $Code) { throw '-Pair を使うときは -Code(6 桁のペア設定コード)も指定します。' }
    Write-Host "ペア設定: $Pair"
    & $adb pair $Pair $Code
    if ($LASTEXITCODE -ne 0) { throw 'ペア設定に失敗しました。コードの有効期限切れなら、タブレットでもう一度コードを出してください。' }
}

Write-Host "接続: $Connect"
$out = & $adb connect $Connect 2>&1 | Out-String
Write-Host $out.Trim()
if ($out -notmatch 'connected to|already connected') { throw '接続できませんでした。ワイヤレスデバッグが ON か、IP:ポートが最新かを確認してください(ポートは ON/OFF のたびに変わります)。' }

Write-Host 'インストール中...'
& $adb -s $Connect install -r $apk
if ($LASTEXITCODE -ne 0) { throw 'インストールに失敗しました。' }

& $adb -s $Connect shell am start -n com.example.tasktablet/.MainActivity | Out-Null
Write-Host '完了: タブレットで「タスク管理」が起動します。'
