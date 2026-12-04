# Release Process & Versioning Policy — Escareal WeChat

## 1. Semantic Versioning

- `versionName` follows `MAJOR.MINOR.PATCH` (e.g., `1.1.0`) in `gradle/libs.versions.toml`.
- `versionCode` strictly increases by `+1` for every public release (`8` for `v1.1.0`).
- Git tags use the format `v<versionName>` (e.g., `v1.1.0`).
- **Batching Rule**: Do not cut a new public release for every individual bug fix. Accumulate fixes on a release branch, run full security + VM regression tests, and publish one unified signed release.

## 2. Release Signing Rules

- Formal releases **MUST** be signed with the persistent 4096-bit RSA PKCS12 release keystore (`ESCAREAL_WECHAT_KEYSTORE_FILE`, `ESCAREAL_WECHAT_KEYSTORE_PASSWORD`, `ESCAREAL_WECHAT_KEY_ALIAS`, `ESCAREAL_WECHAT_KEY_PASSWORD`).
- **Debug signing is strictly forbidden** for public releases. `scripts/build-root-module.ps1 -Release` automatically verifies via `apksigner` that the APK is signed by a non-Debug certificate using APK Signature Scheme v2/v3/v4 (`v1 = false`).
- Keep the keystore and password file **outside** the Git repository with restricted user-only file ACLs. Back it up offline securely.

## 3. Pre-Release Gate Checklist

1. **Unit Tests**: `.\gradlew.bat :app:testStandardDebugUnitTest` passes 100%.
2. **Signed Build**: `powershell -ExecutionPolicy Bypass -File scripts\build-root-module.ps1 -Release -WriteRepoMetadata` succeeds and produces:
   - `dist/Escareal-WeChat-<ver>-standard-release.apk`
   - `dist/Escareal-WeChat-<ver>-zygisk.zip`
   - `dist/update-manifest.json`, `update.json`, `mmrl/json/modules.json`, `mmrl/config.json`
3. **Automated Security & Binary Gate**: `powershell -ExecutionPolicy Bypass -File scripts\security-check.ps1 -ApkPath dist\Escareal-WeChat-<ver>-standard-release.apk` passes:
   - Zero `CN=Android Debug` signature
   - Zero `REQUEST_INSTALL_PACKAGES` permission
   - Zero exported `UpdateActivity` or debug showcase activities
   - All `arm64-v8a` `.so` files uncompressed and `PT_LOAD` 16KB aligned (`0x4000`)
   - Zero hardcoded IPv4 addresses or unauthorized remote endpoints
4. **VM / Device Verification**:
   - Install Release APK, verify permissions, verify 0-byte unsolicited network traffic, verify Light/Dark UI & 0 crashes.
   - Install Release Root ZIP on Magisk/Zygisk VM, run `action.sh`, verify upgrade/uninstall lifecycle.
5. **Documentation & SBOM**:
   - Update `CHANGELOG.md`, `docs/SBOM.md`, `docs/SECURITY_AUDIT_REPORT.md`, `docs/TEST_REPORT.md`, `docs/PLATFORM_SUBMISSION_STATUS.md`.
6. **Publish**:
   - Commit metadata & docs, create annotated Git tag `v<ver>`, push branch + tag, upload Release APK, Root ZIP, `update-manifest.json`, and `SHA256SUMS.txt` to GitHub Releases.
