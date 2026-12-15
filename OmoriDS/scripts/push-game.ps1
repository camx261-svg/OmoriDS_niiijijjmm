# Dev helper (until the launcher exists): install the APK, copy the game + key to the Thor, launch, show logs.
#   .\scripts\push-game.ps1            # install + push game (first time, ~1.7 GB) + key + launch
#   .\scripts\push-game.ps1 -SkipGame  # rebuild/reinstall only, keep the game already on the device
param(
    [switch]$SkipGame,
    [switch]$SkipBuild,
    [string]$Adb = "Z:\Android\Sdk\platform-tools\adb.exe"
)
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
$pkg = "com.omorids"
$dest = "/sdcard/Android/data/$pkg/files"

if (-not $SkipBuild) {
    $env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.20.101-hotspot"
    Push-Location "$root\android"
    try { .\gradlew.bat assembleDebug --console=plain -q; if ($LASTEXITCODE) { throw "build failed" } } finally { Pop-Location }
}

& $Adb install -r "$root\android\app\build\outputs\apk\debug\app-debug.apk"
& $Adb shell mkdir -p "$dest/OMORI"

if (-not $SkipGame) {
    # Only www/ is needed: the Windows runtime (nw.dll etc.) is replaced by the WebView.
    # adb push can't create folders inside Android/data on Android 13 ("secure_mkdirs failed"),
    # but the shell can: build the folder tree first, then push into it.
    $www = "$root\OMORI\www"
    $dirs = @("www") + (Get-ChildItem $www -Recurse -Directory | ForEach-Object {
        "www/" + $_.FullName.Substring($www.Length + 1).Replace('\', '/')
    })
    for ($i = 0; $i -lt $dirs.Count; $i += 40) {
        $batch = $dirs[$i..([Math]::Min($i + 39, $dirs.Count - 1))] | ForEach-Object { "'$dest/OMORI/$_'" }
        & $Adb shell "mkdir -p $($batch -join ' ')"
    }
    & $Adb push $www "$dest/OMORI/"
    # Pushed files belong to the shell user; let the app (same group) overwrite saves etc.
    & $Adb shell chmod -R g+rw "$dest/OMORI"
}
& $Adb push "$root\dev\omori.key" "$dest/omori.key"

& $Adb shell am force-stop $pkg
& $Adb logcat -c
& $Adb shell monkey -p $pkg -c android.intent.category.LAUNCHER 1 | Out-Null
Write-Host "`n--- logs (Ctrl+C to stop) ---"
& $Adb logcat -s OmoriGame:V OmoriFs:V chromium:W
