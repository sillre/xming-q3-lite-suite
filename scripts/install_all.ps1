param(
    [Parameter(Mandatory=$true)]
    [string]$ProjectorIP
)

$target = "${ProjectorIP}:5555"
Write-Output "Connecting to $target ..."
adb connect $target
Start-Sleep -Seconds 2

$apks = @(
    "1_LiteHome-v1.3-xming-q3.apk",
    "2_SimpleLive-TV-ColorEnhance-v1.27.12-v7a.apk",
    "3_FongMi-TVBox-v5.9.3-leanback-v7a.apk"
)

$baseDir = Split-Path -Parent $PSScriptRoot
$assetDir = Join-Path $baseDir "release_assets"
if (!(Test-Path $assetDir)) { $assetDir = $baseDir }

foreach ($apkName in $apks) {
    $full = Join-Path $assetDir $apkName
    if (Test-Path $full) {
        Write-Output "Installing $apkName ..."
        adb -s $target install -r $full
    } else {
        Write-Output "[SKIP] Not found: $full"
    }
}

Write-Output "Granting WRITE_SECURE_SETTINGS for Bed/Chair screen mode presets & enabling LiteHome Home takeover..."
adb -s $target shell "pm grant com.maomao.litehome android.permission.WRITE_SECURE_SETTINGS; settings put secure enabled_accessibility_services ''; settings put secure accessibility_enabled 0; sleep 1; settings put secure enabled_accessibility_services com.maomao.litehome/com.maomao.litehome.HomeCatcherService; settings put secure accessibility_enabled 1"
adb -s $target shell "am start -n com.maomao.litehome/.MainActivity"
Write-Output "All done!"
