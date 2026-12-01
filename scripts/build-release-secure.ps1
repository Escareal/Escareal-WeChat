param(
    [string]$Keystore = "D:\WeKite-Build-Sandbox\signing\escareal-wechat-release.jks",
    [string]$Alias = "escareal-wechat"
)

$ErrorActionPreference = "Stop"
$project = "D:\WeKite-Build-Sandbox\source\WeKite-Private"
$buildScript = Join-Path $project "scripts\build-private-windows.ps1"
$aapt2 = "C:\Users\Administrator\AppData\Local\Android\Sdk\build-tools\37.0.0\apksigner.bat"

if (-not (Test-Path -LiteralPath $Keystore)) {
    throw "Keystore not found: $Keystore"
}
if (-not (Test-Path -LiteralPath $buildScript)) {
    throw "Build script not found: $buildScript"
}
if (-not (Test-Path -LiteralPath $aapt2)) {
    throw "apksigner not found: $aapt2"
}

function Read-PlainPassword([string]$Prompt) {
    $secure = Read-Host $Prompt -AsSecureString
    if ($null -eq $secure -or $secure.Length -eq 0) {
        throw "Password was not provided"
    }
    $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
    }
}

$storePassword = $null
$keyPassword = $null
try {
    $storePassword = Read-PlainPassword "Keystore password"
    $keyPassword = Read-PlainPassword "Key password"

    $env:ESCAREAL_WECHAT_KEYSTORE_FILE = $Keystore
    $env:ESCAREAL_WECHAT_KEYSTORE_PASSWORD = $storePassword
    $env:ESCAREAL_WECHAT_KEY_ALIAS = $Alias
    $env:ESCAREAL_WECHAT_KEY_PASSWORD = $keyPassword

    & $buildScript -Command build
    if ($LASTEXITCODE -ne 0) {
        throw "Build failed with exit code $LASTEXITCODE"
    }

    $apk = Join-Path $project "app\build\outputs\apk\standard\release\WeKite-1.0.0-standard-release.apk"
    if (-not (Test-Path -LiteralPath $apk)) {
        throw "Release APK not found: $apk"
    }

    & $aapt2 verify --verbose --print-certs $apk
    if ($LASTEXITCODE -ne 0) {
        throw "APK signature verification failed"
    }

    $hash = (Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash.ToLowerInvariant()
    $size = (Get-Item -LiteralPath $apk).Length

    # Keep a signed staging copy so a later unsigned build cannot destroy it.
    $stagingDir = "D:\WeKite-Build-Sandbox\dist"
    New-Item -ItemType Directory -Path $stagingDir -Force | Out-Null
    $stamp = Get-Date -Format "yyyyMMdd-HHmmss"
    $staging = Join-Path $stagingDir "WeKite-1.0.0-signed-staging-$stamp.apk"
    Copy-Item -LiteralPath $apk -Destination $staging
    "$hash  $([IO.Path]::GetFileName($staging))" |
        Out-File -LiteralPath "$staging.sha256" -Encoding ascii

    Write-Output "APK=$apk"
    Write-Output "SIGNED_STAGING=$staging"
    Write-Output "SIZE=$size"
    Write-Output "SHA256=$hash"
} finally {
    Remove-Item Env:ESCAREAL_WECHAT_KEYSTORE_FILE -ErrorAction SilentlyContinue
    Remove-Item Env:ESCAREAL_WECHAT_KEYSTORE_PASSWORD -ErrorAction SilentlyContinue
    Remove-Item Env:ESCAREAL_WECHAT_KEY_ALIAS -ErrorAction SilentlyContinue
    Remove-Item Env:ESCAREAL_WECHAT_KEY_PASSWORD -ErrorAction SilentlyContinue
    $storePassword = $null
    $keyPassword = $null
}
