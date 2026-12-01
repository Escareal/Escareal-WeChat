# WeKite — Agent Guide

## Build

```powershell
pwsh -File scripts/build-private-windows.ps1 -Command build
pwsh -File scripts/build-private-windows.ps1 -Command zygisk
```

- JDK 21.0.8
- **Gradle does NOT build the Rust native lib.** `gradlew assemble*` only packages whatever
  prebuilt `libwekit_native.so` already sits in `app/src/main/jniLibs/<abi>/`. Compiling
  `app/src/main/rust/wekit-native` and refreshing those `.so` files is xtask's job
  (`task_build_native`), so **always go through xtask** — running Gradle directly will silently
  ship a stale native lib. Requires Rust 1.98.1 GNU, Android NDK r30 Beta 1, and both
  `aarch64-linux-android` and `armv7-linux-androideabi` Rust targets.
- The Windows private build uses the existing standalone NDK only when
  `WEKITE_NDK_DIR/source.properties` matches the version pinned in the catalog.
- The offline Maven repository and local Gradle launcher are build-environment details; they are
  not application functionality. Never claim a device test without a connected test phone.
- AGP 9, Gradle 9.7.1, version catalog in `gradle/libs.versions.toml`

## Project Structure

- `app/` — main Android module, entrypoints, hooks, UI, native Rust lib
- `libs/common/annotation-scanner/` — KSP annotation processor (`@Feature` scanner)
- `libs/common/libxposed-api/` — compileOnly LibXposed API interface stubs (compileOnly since they are provided by user's Xposed framework)
- `libs/common/bsh/` — submodule: forked BeanShell interpreter with snapshot serialization (`BshSnapshot`, `BshSnapshotHelper`); snapshots are encrypted AST byte representations used by the WAuxiliary Xposed module; `app/src/main/java/com.github.wekite/utils/BshSnapshotDecompiler.kt` — decompiles encrypted BeanShell snapshot files back into Java-like source code; the AES key was recovered from WAuxiliary's decompiled source
- `libs/common/reflekt/` — submodule: reflection utility library (`dev.ujhhgtg.reflekt`)
- `libs/common/stubs/` — compileOnly stubs for WeChat and Android hidden classes
- `buildSrc/` — custom Gradle tasks: `GenerateMethodHashesTask` (`IResolveDex` `resolveDex` method MD5 cache), `GenerateNewFeaturesTask` (features whose source file was added within 30 days of the HEAD commit → `NewFeatures.ADDED_AT_BY_NAME`, backing the 新功能 pseudo-category)
- `xtask/` — build orchestration behind `./x`: native-lib compilation + NDK linker config, APK
  assembly via Gradle, and Zygisk module packaging/flashing

## Entry Points & Architecture

- Xposed entry: `com.github.wekite.loader.entry.xp51.Xp51HookEntry` (legacy Xposed API 51+) and Zygisk native entry via `ZygiskEntry` / `LxpHookEntry` (standard build)
- Unified flow: `UnifiedEntryPoint.entry()` → `StartupAgent.startup()` → `WeLauncher.init()`
- Hook items annotated with `@Feature(path, description)`, auto-discovered by KSP annotation scanner at compile time
- Base classes: `SwitchFeature` (toggle on/off), `ClickableFeature` (toggle on/off with onClick event), `ApiFeature` (always-on), `BaseFeature` (abstract base, do not use directly)
- DEX analysis via DexKit with `IResolveDex` interface; method resolve body MD5-hashed for cache (
  `GenerateMethodHashesTask`)
- DEX-resolved targets DSL: `val methodTarget by dexMethod()` `val classTarget by dexClass()` delegate → `methodTarget.hookBefore { ... }`, `val method: Method = methodTarget.method`, `val clazz = classTarget.clazz`
- UI: Jetpack Compose + Material 3, dialogs written using `showComposeDialog` and `AlertDialogContent`
- Config: MMKV via `WePrefs`
- Logging: via `WeLogger`

## Key Conventions

- Module namespace: `com.github.wekite`; application ID: `dev.escareal.wechat`; module ID: `escareal_wechat`
- Min SDK 28, target SDK 37, compile SDK 37
- Host: `com.tencent.mm`; LSPosed feature compatibility is version-specific. Zygisk currently accepts
  only 8.0.80 (versionCode 3220) and the pinned signer, and is further gated by the WebUI runtime
  target allow-list. Current host info in `HostInfo`.
- Process targeting via `TargetProcesses`: override `startup()` to check
  `TargetProcesses.isInMain` / `TargetProcesses.currentType`. Default: main process only.
- JVM unit tests live under `app/src/test`; native/xtask tests run only when explicitly requested.
  Manual testing on real WeChat remains mandatory for hook behavior.
- The old `JsApiExposer` path referenced by earlier documentation no longer exists; keep any current
  JS API declaration/source pair synchronized if it is reintroduced.
- NEVER wrap `hookBefore` and `hookAfter` in a `try-catch`/`runCatching` block. They should NOT fail. If they fail, then it's the module developer's problem.
- Use `WePrefs.Companion.prefOption` delegates to declare & use preference items easily.
- Teardown/revert on `onDisable` is **best-effort by design**, not a requirement. Many features
  irreversibly modify the host view tree; fully reverting them would need complex state management
  and syncing for little gain, so having the user restart WeChat is the accepted approach. Do NOT
  report "feature does not undo its changes in `onDisable`" as a bug.

## Naming Conventions

- 群聊: WeChat: chatroom; WeKite: group/群组
- 朋友圈: WeChat: sns; WeKite: moment

## Context you need

- WeChat decompiled sources are not part of this repository and must not be committed.
- No decrypted personal chat database is used by this branch. Do not read, upload, or write one.

## CI

- This private branch has no configured Git remote and no CI publication workflow.
- Builds and artifacts stay in the isolated D-drive workspace; see `VERSIONING.md`.
