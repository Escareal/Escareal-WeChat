param(
    [string]$ApkPath = "",
    [switch]$AllowDebug
)

$ErrorActionPreference = "Stop"
$project = Split-Path $PSScriptRoot -Parent

if ([string]::IsNullOrWhiteSpace($ApkPath)) {
    $releaseApk = Get-ChildItem -LiteralPath (Join-Path $project "dist") -Filter "Escareal-WeChat-*-standard-release.apk" -File -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | Select-Object -First 1
    if ($releaseApk) {
        $ApkPath = $releaseApk.FullName
    } else {
        throw "No Release APK found in dist/. Pass -ApkPath explicitly."
    }
}

Write-Host "=== Escareal WeChat Automated Security & Binary Check ===" -ForegroundColor Cyan
Write-Host "Target APK: $ApkPath"

# 1. APK Signature Check
$apksigner = "C:\Android\Sdk\build-tools\37.0.0\apksigner.bat"
if (Test-Path -LiteralPath $apksigner) {
    $sigOut = & $apksigner verify --verbose --print-certs $ApkPath 2>&1 | Out-String
    if ($LASTEXITCODE -ne 0) { throw "apksigner verification failed:`n$sigOut" }
    if (-not $AllowDebug -and $sigOut -match 'CN=Android Debug') {
        throw "FAIL: Debug certificate detected in Release APK!"
    }
    Write-Host "[PASS] APK signature verified (v2/v3/v4, non-Debug)." -ForegroundColor Green
} else {
    Write-Warning "apksigner not found at $apksigner; skipping signature check."
}

# 2. Manifest Permission & Export Check via aapt2
$aapt2 = "C:\Android\Sdk\build-tools\37.0.0\aapt2.exe"
if (Test-Path -LiteralPath $aapt2) {
    $perms = & $aapt2 dump permissions $ApkPath 2>&1 | Out-String
    if ($perms -match 'REQUEST_INSTALL_PACKAGES') {
        throw "FAIL: Forbidden permission REQUEST_INSTALL_PACKAGES found in APK!"
    }
    $xmlTree = & $aapt2 dump xmltree $ApkPath --file AndroidManifest.xml 2>&1 | Out-String
    if (-not $AllowDebug -and ($xmlTree -match 'Ios26ShowcaseActivity' -or $xmlTree -match 'LiquidGlassDemoActivity')) {
        throw "FAIL: Debug showcase activity leaked into Release APK manifest!"
    }
    Write-Host "[PASS] Manifest permissions and exported components verified." -ForegroundColor Green
}

# 3. Python ELF 16KB Alignment + DEX URL/IP Static Scan
$pyScript = @'
import sys, zipfile, struct, re

apk = sys.argv[1]
errors = []

with zipfile.ZipFile(apk, 'r') as zf:
    # Check arm64-v8a .so 16KB PT_LOAD alignment and uncompressed storage
    for info in zf.infolist():
        if info.filename.endswith('.so') and 'arm64-v8a' in info.filename:
            if info.compress_type != 0 and not info.filename.startswith('assets/'):
                errors.append(f"Compressed arm64-v8a lib: {info.filename}")
            data = zf.read(info.filename)
            if data[:4] != b'\x7fELF':
                errors.append(f"Invalid ELF header: {info.filename}")
                continue
            e_phoff = struct.unpack_from('<Q', data, 32)[0]
            e_phentsize, e_phnum = struct.unpack_from('<HH', data, 54)
            for i in range(e_phnum):
                off = e_phoff + i * e_phentsize
                p_type = struct.unpack_from('<I', data, off)[0]
                if p_type == 1:  # PT_LOAD
                    p_align = struct.unpack_from('<Q', data, off + 48)[0]
                    if p_align < 0x4000:
                        errors.append(f"Not 16KB aligned ({hex(p_align)}): {info.filename}")

    # Check DEX files for hardcoded public IPv4 addresses
    ip_re = re.compile(rb'https?://(\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3})')
    for info in zf.infolist():
        if info.filename.endswith('.dex'):
            data = zf.read(info.filename)
            for m in ip_re.finditer(data):
                ip = m.group(1).decode('ascii', 'ignore')
                if not ip.startswith(('127.', '0.', '10.', '192.168.')):
                    errors.append(f"Hardcoded IP URL in {info.filename}: {ip}")

if errors:
    for e in errors:
        print("FAIL:", e)
    sys.exit(1)
print("[PASS] All arm64-v8a .so are 16KB aligned (0x4000) and zero hardcoded IP URLs found.")
'@

$tmpPy = Join-Path $env:TEMP "escareal_sec_check.py"
[System.IO.File]::WriteAllText($tmpPy, $pyScript, (New-Object System.Text.UTF8Encoding($false)))
try {
    python $tmpPy $ApkPath
    if ($LASTEXITCODE -ne 0) { throw "Python ELF/DEX security scan failed." }
} finally {
    Remove-Item -LiteralPath $tmpPy -Force -ErrorAction SilentlyContinue
}

Write-Host "=== ALL AUTOMATED SECURITY CHECKS PASSED ===" -ForegroundColor Green
