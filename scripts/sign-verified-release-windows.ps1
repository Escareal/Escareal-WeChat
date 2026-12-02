[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string]$UnsignedApk,
    [Parameter(Mandatory)]
    [ValidatePattern('^[0-9A-Fa-f]{64}$')]
    [string]$UnsignedSha256,
    [Parameter(Mandatory)]
    [string]$OutputDirectory
)

$ErrorActionPreference = 'Stop'
$apk = (Resolve-Path -LiteralPath $UnsignedApk).Path
if ((Get-FileHash -LiteralPath $apk -Algorithm SHA256).Hash -ne $UnsignedSha256) {
    throw 'Release APK differs from the inspected build.'
}

$sandbox = Split-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) -Parent
$dist = (Resolve-Path -LiteralPath (Join-Path $sandbox 'dist')).Path
$output = [IO.Path]::GetFullPath($OutputDirectory)
if (-not $output.StartsWith($dist + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Select a new output subdirectory under the isolated dist directory.'
}
if (Test-Path -LiteralPath $output) { throw 'The signing output directory already exists.' }
if (-not (Test-Path -LiteralPath (Split-Path $output -Parent) -PathType Container)) {
    throw 'The output parent directory must exist.'
}
if (-not (Split-Path $output -Parent).Equals($dist, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Select a direct child of the isolated dist directory.'
}
if ((Get-Item -LiteralPath $dist).Attributes.HasFlag([IO.FileAttributes]::ReparsePoint)) {
    throw 'The signing output parent must be a regular directory.'
}

$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
$env:JAVA_HOME = if ($env:WEKITE_JDK) { $env:WEKITE_JDK } else { 'C:\Program Files\Android\openjdk\jdk-21.0.8' }
$tools = Join-Path $sdk 'build-tools\37.0.0'
$signer = Join-Path $tools 'apksigner.bat'
$zipalign = Join-Path $tools 'zipalign.exe'
$keystore = Join-Path $sandbox 'signing\escareal-wechat-release.jks'
$expectedCert = '779db8d6c3c2702dac304c030fc14487c38460a5440449c7d705a5c3be67dd9a'

& $zipalign -c -P 16 4 $apk
if ($LASTEXITCODE -ne 0) { throw 'Unsigned APK failed APK alignment verification.' }

New-Item -ItemType Directory -Path $output | Out-Null
$pending = Join-Path $output 'pending-verification.apk'
$final = Join-Path $output 'Escareal-WeChat-1.0.0-arm64-v8a-candidate.apk'

# apksigner prompts in the local console. Credentials are never CLI arguments.
& $signer sign --ks $keystore --ks-key-alias escareal-wechat --v4-signing-enabled false --out $pending $apk
if ($LASTEXITCODE -ne 0) { throw 'APK signing failed.' }

$signature = & $signer verify --verbose --print-certs $pending
if ($LASTEXITCODE -ne 0) { throw 'Signed APK did not verify.' }
$signatureText = $signature -join [Environment]::NewLine
$certificates = [regex]::Matches($signatureText, '(?im)certificate SHA-256 digest:\s*([0-9a-f]{64})') |
    ForEach-Object { $_.Groups[1].Value.ToLowerInvariant() } | Sort-Object -Unique
if (@($certificates).Count -ne 1 -or $certificates -ne $expectedCert -or
    $signatureText -notmatch '(?m)^Number of signers: 1\s*$') {
    throw 'APK signing certificate does not match the prior Escareal release.'
}
& $zipalign -c -P 16 4 $pending
if ($LASTEXITCODE -ne 0) { throw 'Signed APK failed APK alignment verification.' }

[IO.File]::Move($pending, $final)
$hash = (Get-FileHash -LiteralPath $final -Algorithm SHA256).Hash.ToLowerInvariant()
"$hash  $([IO.Path]::GetFileName($final))" | Set-Content -LiteralPath "$final.sha256" -Encoding ascii
$signatureText | Set-Content -LiteralPath "$final.signature.txt" -Encoding utf8
Write-Output "APK=$final"
Write-Output "SHA256=$hash"
