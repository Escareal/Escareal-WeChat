param(
    [ValidateSet("build", "zygisk")]
    [string]$Command = "build"
)

$ErrorActionPreference = "Stop"
$project = Split-Path $PSScriptRoot -Parent
$sandbox = Split-Path (Split-Path $project -Parent) -Parent
$jdk = if ($env:WEKITE_JDK) { $env:WEKITE_JDK } else { "C:\Program Files\Android\openjdk\jdk-21.0.8" }
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "C:\Users\Administrator\AppData\Local\Android\Sdk" }
$ndk = if ($env:WEKITE_NDK_DIR) { $env:WEKITE_NDK_DIR } else { Join-Path $sandbox "ndk\android-ndk-r30-beta1" }
$gradle = if ($env:WEKITE_GRADLE_LAUNCHER) { $env:WEKITE_GRADLE_LAUNCHER } else { Join-Path $sandbox "gradle-9.7.1\bin\gradle.bat" }
$offlineMaven = Join-Path $sandbox "offline-maven"
$libvpx = Join-Path $sandbox "third_party-src\libvpx-1.16.0.tar.gz"
$rustBin = Join-Path $sandbox "rustup-home\toolchains\1.98.1-x86_64-pc-windows-gnu\bin"
$w64 = Join-Path $sandbox "tools\w64devkit\bin"
$perl = Join-Path $sandbox "tools\strawberry-perl-5.42.3.1\perl\bin"
$perlC = Join-Path $sandbox "tools\strawberry-perl-5.42.3.1\c\bin"
$mingit = Join-Path $sandbox "tools\mingit\cmd"
$mingitUsr = Join-Path $sandbox "tools\mingit\usr\bin"
$aapt2 = Join-Path $sdk "build-tools\37.0.0\aapt2.exe"

foreach ($path in @($jdk, $sdk, $ndk, $gradle, $offlineMaven, $libvpx, $rustBin, $w64, $perl, $perlC, $mingit)) {
    if (-not (Test-Path -LiteralPath $path)) {
        throw "Required build path does not exist: $path"
    }
}

$env:JAVA_HOME = $jdk
$env:ANDROID_HOME = $sdk
$env:ANDROID_SDK_ROOT = $sdk
$env:WEKITE_NDK_DIR = $ndk
$env:WEKITE_OFFLINE_MAVEN = $offlineMaven
$env:WEKITE_LIBVPX_ARCHIVE = $libvpx
$env:WEKITE_TAR = "C:\Windows\System32\tar.exe"
$env:WEKITE_SH = Join-Path $w64 "sh.exe"
$env:WEKITE_GRADLE_LAUNCHER = $gradle
$env:GRADLE_USER_HOME = Join-Path $sandbox "gradle-home"
$env:RUSTUP_HOME = Join-Path $sandbox "rustup-home"
$env:CARGO_HOME = Join-Path $sandbox "cargo-home"
$env:LIBCLANG_PATH = Join-Path $ndk "toolchains\llvm\prebuilt\windows-x86_64\bin"
$env:CARGO_TARGET_X86_64_PC_WINDOWS_GNU_LINKER = Join-Path $w64 "gcc.exe"
$env:LIBRARY_PATH = Join-Path $sandbox "rustup-home\toolchains\1.98.1-x86_64-pc-windows-gnu\lib\rustlib\x86_64-pc-windows-gnu\lib\self-contained"
$env:PATH = "$rustBin;$perl;$perlC;$mingitUsr;$env:LIBCLANG_PATH;$w64;$mingit;$env:JAVA_HOME\bin;" + $env:PATH

$env:WEKITE_GRADLE_EXTRA_ARGS = @(
    "--offline",
    "--no-daemon",
    "--no-configuration-cache",
    "--console=plain",
    "-Pandroid.aapt2FromMavenOverride=$aapt2",
    "-x", ":libs:common:bsh:jjtreeGen",
    "-x", ":libs:common:bsh:javaccGen",
    "-x", ":libs:common:stubs:extractReleaseAnnotations",
    "-x", ":libs:common:bsh:extractReleaseAnnotations",
    "-x", ":libs:common:bsh:lintVitalAnalyzeRelease",
    "-x", ":libs:common:bsh:lintVitalRelease",
    "-x", ":libs:common:stubs:lintVitalAnalyzeRelease",
    "-x", ":libs:common:stubs:lintVitalRelease",
    "-x", ":app:lintVitalAnalyzeStandardRelease",
    "-x", ":app:lintVitalStandardRelease"
) -join " "

$cargo = Join-Path $rustBin "cargo.exe"

# Stage the Zygisk module install tree into APK assets so the single APK can
# self-deploy to /data/adb/modules/escareal_wechat at runtime (user-initiated).
function Stage-ZygiskAssets {
    $assets = Join-Path $project "app\src\main\assets\zygisk-module"
    if (Test-Path -LiteralPath $assets) {
        [System.IO.Directory]::Delete($assets, $true)
    }
    New-Item -ItemType Directory -Path $assets -Force | Out-Null

    $tpl = Join-Path $project "wekite-zygisk\template"
    foreach ($f in @("config.sh", "post-fs-data.sh", "service.sh", "action.sh", "uninstall.sh")) {
        Copy-Item -LiteralPath (Join-Path $tpl $f) -Destination (Join-Path $assets $f) -Force
    }
    Copy-Item -LiteralPath (Join-Path $tpl "webroot") -Destination (Join-Path $assets "webroot") -Recurse -Force

    # Keep the embedded module.prop version in lockstep with the APK version.
    $versionsFile = Join-Path $project "gradle\libs.versions.toml"
    $versionsText = [System.IO.File]::ReadAllText($versionsFile, [System.Text.Encoding]::UTF8)
    $versionName = [regex]::Match($versionsText, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value
    $versionCode = [regex]::Match($versionsText, 'versionCode\s*=\s*"([^"]+)"').Groups[1].Value
    if ([string]::IsNullOrWhiteSpace($versionName) -or [string]::IsNullOrWhiteSpace($versionCode)) {
        throw "versionName/versionCode missing from $versionsFile"
    }
    $prop = [System.IO.File]::ReadAllText((Join-Path $tpl "module.prop"), [System.Text.Encoding]::UTF8)
    $prop = $prop -replace '\$\{moduleId\}', 'escareal_wechat'
    $prop = $prop -replace '\$\{moduleName\}', 'Escareal WeChat'
    $prop = $prop -replace '\$\{versionName\}', $versionName
    $prop = $prop -replace '\$\{versionCode\}', $versionCode
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText((Join-Path $assets "module.prop"), $prop, $utf8NoBom)

    # Rename lib<soname>.so -> zygisk/<abi>.so (KernelSU/Zygisk Next convention).
    $native = Join-Path $project "wekite-zygisk\output\native\release\lib"
    $zyg = Join-Path $assets "zygisk"
    New-Item -ItemType Directory -Path $zyg -Force | Out-Null
    Copy-Item -LiteralPath (Join-Path $native "arm64-v8a\libwekite_zygisk.so") -Destination (Join-Path $zyg "arm64-v8a.so") -Force
    Copy-Item -LiteralPath (Join-Path $native "armeabi-v7a\libwekite_zygisk.so") -Destination (Join-Path $zyg "armeabi-v7a.so") -Force
}

if ($Command -eq "zygisk") {
    & $cargo run --release -p xtask --offline -- zygisk build --apk-release --release
} else {
    & $cargo run --release -p xtask --offline -- zygisk native --release
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Stage-ZygiskAssets
    & $cargo run --release -p xtask --offline -- build --release --flavor standard
}
exit $LASTEXITCODE
