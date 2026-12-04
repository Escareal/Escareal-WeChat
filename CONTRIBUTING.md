# Contributing to Escareal WeChat

Thank you for contributing to **Escareal WeChat** (GPL-3.0). This guide applies to both human contributors and AI coding agents maintaining this repository.

## 1. Prerequisites & Build Environment

- **JDK**: 21 (`21.0.8` recommended)
- **Gradle**: 9.7.1 via `./gradlew` / `.\gradlew.bat` (AGP 9.3.0, Kotlin 2.4.20)
- **Android SDK**: `compileSdk = 37`, `targetSdk = 37`, `minSdk = 28`, Build-Tools `37.0.0`
- **Native Rust Toolchain** (only required when rebuilding `libwekit_native.so` or `libwekite_zygisk.so`):
  - Rust `1.98.1` GNU with targets `aarch64-linux-android` and `armv7-linux-androideabi`
  - Android NDK `30.0.14904198` (r30 Beta 1)

### Build Commands (Windows PowerShell)

```powershell
# 1. Run JVM unit tests + Debug APK
.\gradlew.bat :app:testStandardDebugUnitTest :app:assembleStandardDebug --no-daemon --no-configuration-cache --console=plain -x :libs:common:bsh:jjtreeGen -x :libs:common:bsh:javaccGen

# 2. Run static security & ELF 16KB alignment checks
powershell -ExecutionPolicy Bypass -File scripts\security-check.ps1

# 3. Build formal signed Release APK + Unified Root ZIP (requires release keystore env vars)
$env:ESCAREAL_WECHAT_KEYSTORE_FILE = "C:\path\to\escareal-release.jks"
$env:ESCAREAL_WECHAT_KEYSTORE_PASSWORD = "<store-password>"
$env:ESCAREAL_WECHAT_KEY_ALIAS = "escareal_release"
$env:ESCAREAL_WECHAT_KEY_PASSWORD = "<key-password>"
powershell -ExecutionPolicy Bypass -File scripts\build-root-module.ps1 -Release -WriteRepoMetadata
```

> **Important**: Gradle packages prebuilt `.so` files from `app/src/main/jniLibs/<abi>/`. If you change Rust code under `app/src/main/rust/wekit-native`, you must rebuild native libraries via `xtask` (`pwsh -File scripts/build-private-windows.ps1 -Command build`).

## 2. Architecture & Strict Invariants (For Contributors & AI Agents)

1. **Preserve Native Hiding & Module Loading**:
   - Do **not** remove, weaken, or alter Zygisk injection, ART Hook, native library hiding (`wekite-zygisk/native/`, `app/src/main/jniLibs/`), or `StartupAgent.kt` without explicit maintainer approval.
2. **Zero Silent Failures in Hooks**:
   - Never wrap `hookBefore` or `hookAfter` callbacks in blanket `try-catch` / `runCatching` blocks.
3. **Database Gate & Parameterized SQL**:
   - Any new SQLite access in `WeDatabaseApi` or feature hooks must go through `WeChatDatabaseGate` and use parameterized `?` bind arguments (no string interpolation).
4. **Android 15–17 Compatibility**:
   - All `arm64-v8a` `.so` libraries must be stored uncompressed with `PT_LOAD` 16KB alignment (`0x4000`).
   - Use `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)` for dynamic broadcast receivers.
   - Keep `ActivityProxy` compatible with Android 15+ `ClientTransaction.getTransactionItems()`.
5. **UI/UX Consistency**:
   - Keep the Apple iOS 26 Liquid Glass design language (`ui/theme/LiquidGlass*.kt`). Do not re-introduce unstyled Material 3 surfaces or upstream dialogs.
6. **Provenance & Licensing**:
   - Preserve GPL-3.0 headers, `LICENSE`, and upstream attribution notices. Never impersonate upstream authors.
   - Never commit WeChat decompiled sources, personal chat databases, or signing keystores/passwords.

## 3. Pull Request Workflow

1. Create a focused branch from `main` (e.g., `fix/anti-recall-recycle` or `feat/chat-bubble-polish`).
2. Keep changes scoped: fix one bug or implement one enhancement per PR — do not redesign unrelated UI or subsystems.
3. Run:
   - `.\gradlew.bat :app:testStandardDebugUnitTest`
   - `powershell -ExecutionPolicy Bypass -File scripts\security-check.ps1`
4. Fill out `.github/pull_request_template.md` honestly, clearly separating **real device/VM verified** items from **static-only** items.
5. Never claim device/WeChat verification that was not actually executed.
