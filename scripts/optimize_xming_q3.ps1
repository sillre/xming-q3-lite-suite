param(
    [Parameter(Mandatory=$true)]
    [string]$ProjectorIP
)

$target = "${ProjectorIP}:5555"
Write-Output "Connecting to $target ..."
adb connect $target
Start-Sleep -Seconds 2

# Strictly non-essential bloatware only.
# Keeps casting (AirPlayer/Miracast/hpplay/videoplayer), IME (Sogou), keystone, autofocus, imaging, HDMI, Bluetooth, Settings 100% untouched.
$pkgs = @(
    "cn.formovie.fengos.iot",
    "com.xiaomi.smarthome.tv",
    "com.xiaomi.account",
    "com.xiaomi.account.auth",
    "com.formovie.devicestat",
    "com.formovie.apps.update",
    "cn.formovie.fengos.assist",
    "cn.formovie.fengcenter",
    "com.formovie.userguide",
    "cn.formovie.fengos.usermanual",
    "com.formovie.screensaver",
    "com.android.dreams.basic",
    "com.android.printspooler",
    "com.mstar.android.media.tests",
    "fusion.android.tv.demo",
    "com.shafa.market"
)

foreach ($p in $pkgs) {
    $res = adb -s $target shell "pm disable-user --user 0 $p 2>&1"
    Write-Output "$p => $res"
}

Write-Output "Disabling system transition animations for snappier D-pad response..."
adb -s $target shell "settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0; pm trim-caches 512M"

Write-Output "Optimization complete! Reboot the projector once for best memory recovery."
