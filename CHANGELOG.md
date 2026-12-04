# Changelog — Escareal WeChat

All notable changes to **Escareal WeChat** (`dev.escareal.wechat` / `escareal_wechat`) are documented in this file.

## [1.1.2] - 2026-12-04 (`versionCode 10`) — Unified Liquid Glass Chrome

### Visual & UX
- **WeChat Home Bottom Navigation Bar (`ReplaceNavigationBar.kt`)**: Now directly reuses the built-in settings **`LiquidGlassFloatingDock`** (`dockGlassSpec` 62dp crystal glass capsule + live `rememberViewBackdrop(viewPager)` + 2-stage AGSL sliding glass droplet + unread badges, double-tap Home, long-press Discover, and MiniProgram pull-down auto-hide).
- **WeChat Chat Top Bar & Bottom Input Bar (`FloatingChatHeader.kt` / `FloatingChatFooter.kt` / `FloatingChatCardVisuals.kt`)**: Upgraded from static gradients to a real-time hardware `RenderNode` + `RenderEffect` live backdrop pipeline (Vibrancy 1.5x + 6dp Gaussian blur + shared `IOS26_LIQUID_GLASS_OPTICS_SHADER` AGSL SDF edge refraction, 3-tap RGB dispersion, and dual-arc Fresnel crystal rim), dynamically tracking visible height and keyboard/panel translation.

### Release Checksums & Signing Certificate (`v1.1.2`)
- **Standalone Release APK**: `Escareal-WeChat-1.1.2-standard-release.apk` (`13,850,051` bytes)
  - SHA-256: `19c7dc8a042e90e9d6ca6caf5267ba4bc4020c4b8bd2a013837ffba3664ab571`
- **Unified Root Module ZIP**: `Escareal-WeChat-1.1.2-zygisk.zip` (`14,230,760` bytes)
  - SHA-256: `ce37b7b2a0dc98994e7ef9f4e0e339d793e13c796a1a8efce19f1fad2b193b19`
- **APK Signing Certificate SHA-256 Fingerprint** (`CN=Escareal`, RSA 4096-bit, APK Signature Scheme v3):
  - `268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`

## [1.1.1] - 2026-12-04 (`versionCode 9`) — Immutable Signed Release

### Visual & UX
- Restored the previous high-clarity **Liquid Glass** UI (`72cedc26` crystal glass rim, recall capsule, chat top/bottom glass) across the management app, in-WeChat settings, and feature dialogs, while retaining the original redesigned **DEX Cache Update** dialog (`DexResolver.kt`).
- Retained all 14 `v1.1.0` security hardening fixes, Android 15–17 compatibility fixes, 16KB ELF alignment, and untouched Zygisk/native hiding mechanisms.
- Added `module.yaml` (`license: GPL-3.0`) and published as an **Immutable GitHub Release** for official **KernelSU Developer Portal (`modules.kernelsu.org`)** indexing.

### Release Checksums & Signing Certificate (`v1.1.1`)
- **Standalone Release APK**: `Escareal-WeChat-1.1.1-standard-release.apk` (`13,882,811` bytes)
  - SHA-256: `0434abef5cf443d17694b35370c5fc11a7e5e626c984b2824329af5c346a53bd`
- **Unified Root Module ZIP**: `Escareal-WeChat-1.1.1-zygisk.zip` (`14,263,527` bytes)
  - SHA-256: `59d48c842a785a75582946fc7904910b40e5a8470dc384a2ef6994bed3a036a2`
- **APK Signing Certificate SHA-256 Fingerprint** (`CN=Escareal`, RSA 4096-bit, APK Signature Scheme v3):
  - `268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`

## [1.1.0] - 2026-12-04 (`versionCode 8`) — Formal Signed Release

### Visual & UX
- Complete **Apple iOS 26 Liquid Glass** native UI/UX redesign across the external management app, in-WeChat settings entry, category pages, feature dialogs, and Light/Dark modes.
- Original Apple iOS 26 Liquid Glass **DEX Cache Update** dialog (`DexResolver.kt`) with API 31+ real-time window backdrop blur (`FLAG_BLUR_BEHIND`).

### Security Hardening
- **Formal Release Signing**: Switched formal release artifacts to a dedicated 4096-bit RSA PKCS12 release certificate (APK Signature Scheme v3, `v1 = false`) with R8 optimization enabled; `scripts/build-root-module.ps1 -Release` rejects Debug certificates.
- **Database Access Gate (`WeChatDatabaseGate`)**: Made `WeDatabaseApi.db` private, added gate guards to `execStatement`, `transaction`, `getGroupMemberDisplayName`, `getGroupMemberInviter`, and `HideContactsSql.installWrapperHook`, and parameterized SQLite queries (`?` bind args).
- **Minimal Permissions & Surface**: Removed `REQUEST_INSTALL_PACKAGES`; restricted `UpdateActivity` to `android:exported="false"`; moved `Ios26ShowcaseActivity` exclusively to `debug` manifest; aligned `update_file_paths.xml` to `escareal_updates/`.
- **Update Integrity**: `UpdateManifest.kt` now strictly prioritizes direct GitHub HTTPS (`""`) before verified HTTPS mirror fallbacks and validates `versionName` against `^[0-9A-Za-z._+-]{1,40}$`.
- **Root Cache Cleanup Hardening**: `DexCacheManager.kt` now cleans all multi-user/clone WeChat DEX cache directories (`/data/media/*/Android/data/com.tencent.mm/files/escareal_wechat/dex_cache`) with numeric UID, symlink (`[ ! -L ]`), and physical path (`cd -P`/`pwd -P`) checks.
- **Snapshot Decompiler Hardening**: Restricted `BshSnapshotDecompiler.kt` deserialization allow-list to safe AST/value classes only.

### Bug Fixes & Android 15–17 Compatibility
- **Android 15–17 `ClientTransaction`**: Added `getTransactionItems()` support in `ActivityProxy.handleExecuteTransaction` with `getCallbacks()` fallback.
- **16KB Page Size Ready**: Verified all `arm64-v8a` `.so` libraries are stored uncompressed with `0x4000` (`16KB`) `PT_LOAD` alignment.
- **Anti-Recall & Stability**: Added `coreMessageRead = true` in `WeMessageApi.createSimpleMsgInfoAndInsert`; added view-recycling Tag verification in `AntiMessageRecall.kt`; closed `Cursor` instances via `.use` in `WeConversationApi.kt`; fixed corrupted DEX cache key deletion & lifecycle guard in `FeaturesLoader.kt`; moved `progressChannel.close()` into `finally` in `DexResolver.kt`; switched `HideContacts` receiver to `RECEIVER_NOT_EXPORTED`; replaced detached coroutine scopes in `SettingsPager.kt`.

### Governance & Verification
- Added `SECURITY.md`, `CONTRIBUTING.md`, `docs/SBOM.md`, `docs/SECURITY_AUDIT_REPORT.md`, `docs/TEST_REPORT.md`, `docs/INSTALL_GUIDE.md`, `docs/RELEASE_PROCESS.md`, `scripts/security-check.ps1`, and GitHub Issue/PR templates.

### Release Checksums & Signing Certificate (`v1.1.0`)
- **Standalone Release APK**: `Escareal-WeChat-1.1.0-standard-release.apk` (`13,719,047` bytes)
  - SHA-256: `59305d2d5f8f6a83edeb81b2580c2b767a19a5a1fa4aeadc9f2443dd4203f534`
- **Unified Root Module ZIP**: `Escareal-WeChat-1.1.0-zygisk.zip` (`14,099,736` bytes)
  - SHA-256: `6349e6bb1f121afab66a7d610610d606040c910fa9a133b3dd6b099e3dad7fce`
- **APK Signing Certificate SHA-256 Fingerprint** (`CN=Escareal`, RSA 4096-bit, APK Signature Scheme v3):
  - `268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`
