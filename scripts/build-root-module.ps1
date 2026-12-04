param(
    [switch]$SkipGradle,
    [switch]$Release,
    [switch]$Offline,
    [string]$ApkPath = "",
    [string]$VersionNameOverride = "",
    [string]$VersionCodeOverride = "",
    [string]$OutputDir = "",
    [string]$ReleaseNotes = "",
    [switch]$WriteRepoMetadata
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem

$project = Split-Path $PSScriptRoot -Parent
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

# 1. Resolve version from gradle/libs.versions.toml
$versionsFile = Join-Path $project "gradle\libs.versions.toml"
$versionsText = [System.IO.File]::ReadAllText($versionsFile, [System.Text.Encoding]::UTF8)
$versionName = if ($VersionNameOverride) { $VersionNameOverride } else { [regex]::Match($versionsText, 'versionName\s*=\s*"([^"]+)"').Groups[1].Value }
$versionCode = if ($VersionCodeOverride) { $VersionCodeOverride } else { [regex]::Match($versionsText, 'versionCode\s*=\s*"([^"]+)"').Groups[1].Value }
if ([string]::IsNullOrWhiteSpace($versionName) -or [string]::IsNullOrWhiteSpace($versionCode)) {
    throw "Unable to read versionName/versionCode from $versionsFile"
}

# 2. Optionally build standalone APK via Gradle
$buildVariantDir = if ($Release) { "release" } else { "debug" }
$assembleTask = if ($Release) { ":app:assembleStandardRelease" } else { ":app:assembleStandardDebug" }
if (-not $SkipGradle -and [string]::IsNullOrWhiteSpace($ApkPath)) {
    if ($Release -and [string]::IsNullOrWhiteSpace($env:ESCAREAL_WECHAT_KEYSTORE_FILE)) {
        throw "Release build requires ESCAREAL_WECHAT_KEYSTORE_FILE (and password/alias env vars). Debug signing is forbidden for formal releases."
    }
    Write-Host "[1/5] Building standalone APK via Gradle ($assembleTask)..." -ForegroundColor Cyan
    Push-Location $project
    try {
        $gradleArgs = @(":app:testStandardDebugUnitTest", $assembleTask, "--no-daemon", "--no-configuration-cache", "--console=plain", "-x", ":libs:common:bsh:jjtreeGen", "-x", ":libs:common:bsh:javaccGen")
        if ($Offline) { $gradleArgs += "--offline" }
        & .\gradlew.bat @gradleArgs
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE"
        }
    } finally {
        Pop-Location
    }
}

# 3. Locate APK & prebuilt Zygisk native loaders
if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $apkDir = Join-Path $project "app\build\outputs\apk\standard\$buildVariantDir"
    $foundApk = Get-ChildItem -LiteralPath $apkDir -Filter "Escareal-WeChat-*.apk" -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending |
        Select-Object -First 1
    if ($null -eq $foundApk) {
        $foundApk = Get-ChildItem -LiteralPath $apkDir -Filter "*.apk" -File -ErrorAction SilentlyContinue |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
    }
    if ($null -eq $foundApk) {
        throw "No APK found under: $apkDir"
    }
    $ApkPath = $foundApk.FullName
}
if (-not (Test-Path -LiteralPath $ApkPath)) {
    throw "APK not found: $ApkPath"
}

$nativeArm64 = Join-Path $project "wekite-zygisk\output\native\release\lib\arm64-v8a\libwekite_zygisk.so"
$nativeArm32 = Join-Path $project "wekite-zygisk\output\native\release\lib\armeabi-v7a\libwekite_zygisk.so"
foreach ($so in @($nativeArm64, $nativeArm32)) {
    if (-not (Test-Path -LiteralPath $so)) {
        throw "Prebuilt Zygisk native loader not found: $so (build with xtask zygisk native --release)"
    }
}

$outRoot = if ($OutputDir) { $OutputDir } else { Join-Path $project "dist" }
New-Item -ItemType Directory -Path $outRoot -Force | Out-Null

$staging = Join-Path $project "build\root-module\staging-$versionName-$versionCode"
if (Test-Path -LiteralPath $staging) {
    [System.IO.Directory]::Delete($staging, $true)
}
New-Item -ItemType Directory -Path $staging -Force | Out-Null

function Write-LfFile([string]$Path, [string]$Content) {
    $parent = Split-Path $Path -Parent
    if (-not (Test-Path -LiteralPath $parent)) {
        New-Item -ItemType Directory -Path $parent -Force | Out-Null
    }
    $normalized = $Content -replace "`r`n", "`n" -replace "`r", "`n"
    [System.IO.File]::WriteAllText($Path, $normalized, $utf8NoBom)
}

function Copy-LfFile([string]$Source, [string]$Dest) {
    $text = [System.IO.File]::ReadAllText($Source, [System.Text.Encoding]::UTF8)
    Write-LfFile $Dest $text
}

function Get-Sha256Lower([string]$FilePath) {
    (Get-FileHash -LiteralPath $FilePath -Algorithm SHA256).Hash.ToLowerInvariant()
}

Write-Host "[2/5] Staging unified Root module tree (v$versionName / code $versionCode)..." -ForegroundColor Cyan
$tpl = Join-Path $project "wekite-zygisk\template"

# module.prop
$propText = [System.IO.File]::ReadAllText((Join-Path $tpl "module.prop"), [System.Text.Encoding]::UTF8)
$propText = $propText -replace '\$\{moduleId\}', 'escareal_wechat'
$propText = $propText -replace '\$\{moduleName\}', 'Escareal WeChat'
$propText = $propText -replace '\$\{versionName\}', $versionName
$propText = $propText -replace '\$\{versionCode\}', $versionCode
Write-LfFile (Join-Path $staging "module.prop") $propText

# customize.sh
$custText = [System.IO.File]::ReadAllText((Join-Path $tpl "customize.sh"), [System.Text.Encoding]::UTF8)
$custText = $custText -replace '@DEBUG@', 'false'
$custText = $custText -replace '@SONAME@', 'wekite_zygisk'
$custText = $custText -replace '@SUPPORTED_ABIS@', 'arm64 arm'
Write-LfFile (Join-Path $staging "customize.sh") $custText

# Shell scripts & metadata (all normalized to LF)
foreach ($rel in @(
    "verify.sh",
    "post-fs-data.sh",
    "service.sh",
    "config.sh",
    "action.sh",
    "uninstall.sh",
    "sepolicy.rule",
    "META-INF\com\google\android\update-binary",
    "META-INF\com\google\android\updater-script",
    "webroot\index.html",
    "webroot\css\app.css",
    "webroot\js\app.js",
    "webroot\js\bridge.js"
)) {
    Copy-LfFile (Join-Path $tpl $rel) (Join-Path $staging $rel)
}

# License & README notice inside ZIP (GPL-3.0 + upstream attributions)
Copy-LfFile (Join-Path $project "LICENSE") (Join-Path $staging "LICENSE")

# Native Zygisk libraries (unmodified)
New-Item -ItemType Directory -Path (Join-Path $staging "lib\arm64-v8a") -Force | Out-Null
New-Item -ItemType Directory -Path (Join-Path $staging "lib\armeabi-v7a") -Force | Out-Null
Copy-Item -LiteralPath $nativeArm64 -Destination (Join-Path $staging "lib\arm64-v8a\libwekite_zygisk.so") -Force
Copy-Item -LiteralPath $nativeArm32 -Destination (Join-Path $staging "lib\armeabi-v7a\libwekite_zygisk.so") -Force

# Payload APK
New-Item -ItemType Directory -Path (Join-Path $staging "payload") -Force | Out-Null
Copy-Item -LiteralPath $ApkPath -Destination (Join-Path $staging "payload\wekite.apk") -Force

Write-Host "[3/5] Generating SHA-256 verification sidecars..." -ForegroundColor Cyan
$allFiles = Get-ChildItem -LiteralPath $staging -Recurse -File
foreach ($f in $allFiles) {
    $hash = Get-Sha256Lower $f.FullName
    [System.IO.File]::WriteAllText("$($f.FullName).sha256", "$hash`n", $utf8NoBom)
}

Write-Host "[4/5] Creating unified Root module ZIP (POSIX '/' paths)..." -ForegroundColor Cyan
$zipName = "Escareal-WeChat-$versionName-zygisk.zip"
$zipPath = Join-Path $outRoot $zipName
if (Test-Path -LiteralPath $zipPath) {
    Remove-Item -LiteralPath $zipPath -Force
}

$zipStream = [System.IO.File]::Open($zipPath, [System.IO.FileMode]::Create)
try {
    $archive = New-Object System.IO.Compression.ZipArchive($zipStream, [System.IO.Compression.ZipArchiveMode]::Create, $false)
    try {
        $stagingNorm = (Resolve-Path -LiteralPath $staging).Path.TrimEnd('\')
        $packFiles = Get-ChildItem -LiteralPath $stagingNorm -Recurse -File | Sort-Object FullName
        foreach ($f in $packFiles) {
            $relPath = $f.FullName.Substring($stagingNorm.Length + 1).Replace('\', '/')
            $level = if ($relPath -eq "payload/wekite.apk") {
                [System.IO.Compression.CompressionLevel]::NoCompression
            } else {
                [System.IO.Compression.CompressionLevel]::Optimal
            }
            $entry = $archive.CreateEntry($relPath, $level)
            $entryStream = $entry.Open()
            try {
                $inStream = [System.IO.File]::OpenRead($f.FullName)
                try {
                    $inStream.CopyTo($entryStream)
                } finally {
                    $inStream.Dispose()
                }
            } finally {
                $entryStream.Dispose()
            }
        }
    } finally {
        $archive.Dispose()
    }
} finally {
    $zipStream.Dispose()
}

# Copy standalone APK to dist/
$apkOutName = if ($Release) {
    "Escareal-WeChat-$versionName-standard-release.apk"
} else {
    "Escareal-WeChat-$versionName-standard-debug.apk"
}
$apkOutPath = Join-Path $outRoot $apkOutName
Copy-Item -LiteralPath $ApkPath -Destination $apkOutPath -Force

# Verify release signing strictly when -Release is set
$apksigner = "C:\Android\Sdk\build-tools\37.0.0\apksigner.bat"
$signerSha = ""
if (Test-Path -LiteralPath $apksigner) {
    $certOut = & $apksigner verify --print-certs $apkOutPath 2>&1 | Out-String
    if ($Release -and ($LASTEXITCODE -ne 0 -or $certOut -match 'CN=Android Debug')) {
        throw "Release APK signature check failed (unsigned or Debug certificate detected):`n$certOut"
    }
    $m = [regex]::Match($certOut, 'certificate SHA-256 digest:\s*([0-9a-fA-F]{64})')
    if ($m.Success) {
        $signerSha = $m.Groups[1].Value.ToLowerInvariant()
    }
}
if ($Release -and [string]::IsNullOrWhiteSpace($signerSha)) {
    throw "Failed to extract Release APK signer SHA-256 certificate fingerprint."
}

$zipSha = Get-Sha256Lower $zipPath
$apkSha = Get-Sha256Lower $apkOutPath
$zipSize = (Get-Item -LiteralPath $zipPath).Length
$apkSize = (Get-Item -LiteralPath $apkOutPath).Length

Write-Host "[5/5] Packaged artifacts:" -ForegroundColor Green
Write-Host "  Root ZIP : $zipPath ($zipSize bytes, sha256=$zipSha)"
Write-Host "  APK      : $apkOutPath ($apkSize bytes, sha256=$apkSha)"

if ($WriteRepoMetadata) {
    $repo = "Escareal/Escareal-WeChat"
    $tag = "v$versionName"
    $nowIso = [DateTimeOffset]::UtcNow.ToString("yyyy-MM-ddTHH:mm:ssZ")
    $nowUnix = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $notes = if ($ReleaseNotes) { $ReleaseNotes } else { "Escareal WeChat v$versionName：全新 iOS 26 液态玻璃原生 UI，支持 Magisk / KernelSU / KernelSU Next / APatch / SukiSU 统一 Root 模块 ZIP 与独立 LSPosed / Vector APK。" }

    # Reuse signer SHA-256 extracted above

    # Root update.json (Magisk / KernelSU / KernelSU Next / APatch / SukiSU)
    $updateJson = [ordered]@{
        version     = $tag
        versionCode = [int]$versionCode
        zipUrl      = "https://github.com/$repo/releases/download/$tag/$zipName"
        changelog   = "https://raw.githubusercontent.com/$repo/main/CHANGELOG.md"
    } | ConvertTo-Json -Depth 5
    Write-LfFile (Join-Path $project "update.json") ($updateJson + "`n")
    Write-LfFile (Join-Path $outRoot "update.json") ($updateJson + "`n")

    # In-app update-manifest.json
    $manifestJson = [ordered]@{
        schemaVersion           = 1
        channel                 = "stable"
        versionName             = $versionName
        versionCode             = [int]$versionCode
        tagName                 = $tag
        publishedAt             = $nowIso
        releaseNotes            = $notes
        apkAssetName            = $apkOutName
        apkSizeBytes            = $apkSize
        apkSha256               = $apkSha
        signerCertificateSha256 = $signerSha
        minSupportedVersionCode = 1
    } | ConvertTo-Json -Depth 5
    Write-LfFile (Join-Path $outRoot "update-manifest.json") ($manifestJson + "`n")

    # MMRL compatible repository metadata (mmrl/json/modules.json + mmrl/config.json)
    $mmrlModules = [ordered]@{
        name      = "Escareal WeChat Official Repository"
        metadata  = [ordered]@{
            version   = 1
            timestamp = $nowUnix
        }
        modules   = @(
            [ordered]@{
                id          = "escareal_wechat"
                name        = "Escareal WeChat"
                version     = $tag
                versionCode = [int]$versionCode
                author      = "Escareal"
                description = "开源微信增强模块 — iOS 26 液态玻璃原生 UI · 本地配置 · 适配 Magisk / KernelSU / KernelSU Next / APatch / SukiSU (Zygisk) 与多用户分身独立管理。"
                track       = [ordered]@{
                    type      = "online_zip"
                    added     = $nowUnix
                    license   = "GPL-3.0"
                    homepage  = "https://github.com/$repo"
                    source    = "https://github.com/$repo"
                    support   = "https://github.com/$repo/issues"
                    antifeatures = @()
                }
                versions    = @(
                    [ordered]@{
                        timestamp   = $nowUnix
                        version     = $tag
                        versionCode = [int]$versionCode
                        zipUrl      = "https://github.com/$repo/releases/download/$tag/$zipName"
                        changelog   = "https://raw.githubusercontent.com/$repo/main/CHANGELOG.md"
                        size        = $zipSize
                    }
                )
            }
        )
    } | ConvertTo-Json -Depth 10
    Write-LfFile (Join-Path $project "mmrl\json\modules.json") ($mmrlModules + "`n")

    $mmrlConfig = [ordered]@{
        name        = "Escareal WeChat Official Repository"
        base_url    = "https://raw.githubusercontent.com/$repo/main/mmrl/"
        website     = "https://github.com/$repo"
        support     = "https://github.com/$repo/issues"
        donate      = ""
        submission  = "https://github.com/$repo"
        description = "Official MMRL-compatible Root module repository for Escareal WeChat (GPL-3.0)."
    } | ConvertTo-Json -Depth 5
    Write-LfFile (Join-Path $project "mmrl\config.json") ($mmrlConfig + "`n")
    Write-Host "  Updated update.json, dist/update-manifest.json, mmrl/json/modules.json, mmrl/config.json" -ForegroundColor Green
}
