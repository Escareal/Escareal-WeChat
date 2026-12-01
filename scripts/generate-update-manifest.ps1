param(
    [Parameter(Mandatory = $true)][string]$Apk,
    [Parameter(Mandatory = $true)][string]$VersionName,
    [Parameter(Mandatory = $true)][int]$VersionCode,
    [ValidateSet("stable", "beta")][string]$Channel = "stable",
    [Parameter(Mandatory = $true)][string]$TagName,
    [Parameter(Mandatory = $true)][string]$ReleaseNotes,
    [string]$PublishedAt = (Get-Date).ToUniversalTime().ToString("yyyy-MM-ddTHH:mm:ssZ"),
    [int]$MinSupportedVersionCode = 0,
    [string]$Output = ""
)

$ErrorActionPreference = "Stop"
$javaHome = "C:\Program Files\Android\openjdk\jdk-21.0.8"
if (Test-Path -LiteralPath $javaHome) {
    $env:JAVA_HOME = $javaHome
    $env:PATH = "$javaHome\bin;$env:PATH"
}
$apksigner = "C:\Users\Administrator\AppData\Local\Android\Sdk\build-tools\37.0.0\apksigner.bat"

if (-not (Test-Path -LiteralPath $Apk)) { throw "APK not found: $Apk" }
if (-not (Test-Path -LiteralPath $apksigner)) { throw "apksigner not found: $apksigner" }
if ([string]::IsNullOrWhiteSpace($Output)) {
    $Output = Join-Path (Split-Path -Parent $Apk) "update-manifest.json"
}

$appInfo = & "C:\Users\Administrator\AppData\Local\Android\Sdk\build-tools\37.0.0\aapt2.exe" dump badging $Apk
$packageLine = $appInfo | Select-String "package:" | Select-Object -First 1
if (-not $packageLine) { throw "Cannot read APK package info" }
if ($packageLine.Line -notmatch "versionCode='$VersionCode'") {
    throw "versionCode mismatch: expected $VersionCode"
}
if ($packageLine.Line -notmatch "versionName='$([regex]::Escape($VersionName))'") {
    throw "versionName mismatch: expected $VersionName"
}

$certOutput = & $apksigner verify --print-certs $Apk 2>&1
if ($LASTEXITCODE -ne 0) { throw "APK signature verification failed" }
$certLine = $certOutput | Select-String "certificate SHA-256 digest:" | Select-Object -First 1
if (-not $certLine) { throw "Cannot read signer certificate" }
$certSha = $certLine.Line.Substring($certLine.Line.LastIndexOf(":") + 1).Trim().ToLowerInvariant()
if ($certSha -notmatch "^[0-9a-f]{64}$") { throw "Invalid certificate SHA-256" }

$apkSha = (Get-FileHash -LiteralPath $Apk -Algorithm SHA256).Hash.ToLowerInvariant()
$assetName = Split-Path -Leaf $Apk
$manifest = [ordered]@{
    schemaVersion = 1
    channel = $Channel
    versionName = $VersionName
    versionCode = $VersionCode
    tagName = $TagName
    publishedAt = $PublishedAt
    releaseNotes = $ReleaseNotes
    apkAssetName = $assetName
    apkSha256 = $apkSha
    signerCertificateSha256 = $certSha
    minSupportedVersionCode = $MinSupportedVersionCode
}
$json = $manifest | ConvertTo-Json -Depth 4
[IO.File]::WriteAllText($Output, $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Output "MANIFEST=$Output"
Write-Output "APK_SHA256=$apkSha"
Write-Output "CERT_SHA256=$certSha"
