# Software Bill of Materials (SBOM) — Escareal WeChat `v1.1.0`

- **Product**: Escareal WeChat (`dev.escareal.wechat` / `escareal_wechat`)
- **Version**: `1.1.0` (`versionCode = 8`)
- **License**: GNU General Public License v3.0 (`GPL-3.0`)
- **Generated From**: `gradle/libs.versions.toml`, `app/src/main/rust/wekit-native/Cargo.toml`, `wekite-zygisk/native/Cargo.toml`, `libs/`

---

## 1. Android / JVM Runtime Dependencies

| Component | Coordinate | Version | License | Purpose |
| --- | --- | --- | --- | --- |
| AndroidX Core KTX | `androidx.core:core-ktx` | `1.19.0` | Apache-2.0 | Android core compatibility APIs |
| AndroidX AppCompat | `androidx.appcompat:appcompat` | `1.7.1` | Apache-2.0 | Activity & theme compatibility |
| AndroidX Activity / Compose | `androidx.activity:activity-compose` | `1.13.0` | Apache-2.0 | Edge-to-edge & Compose host |
| AndroidX Browser | `androidx.browser:browser` | `1.10.0` | Apache-2.0 | Custom Tabs (external links) |
| AndroidX Lifecycle Runtime | `androidx.lifecycle:lifecycle-runtime-ktx` | `2.11.0` | Apache-2.0 | Lifecycle-aware coroutines |
| AndroidX ProfileInstaller | `androidx.profileinstaller:profileinstaller` | `1.4.1` | Apache-2.0 | ART baseline profile install |
| AndroidX Compose BOM | `androidx.compose:compose-bom` | `2026.06.01` | Apache-2.0 | Jetpack Compose UI/Foundation |
| AndroidX Compose Runtime | `androidx.compose.runtime:runtime` | `1.11.4` | Apache-2.0 | Compose runtime |
| AndroidX Compose Material 3 | `androidx.compose.material3:material3` | `1.5.0-alpha19` | Apache-2.0 | Material 3 primitives (pinned) |
| Google Material Components | `com.google.android.material:material` | `1.14.0` | Apache-2.0 | Material theme resources |
| Material Symbols Icons | `com.composables:icons-material-symbols-outlined(-filled)-cmp` | `2.2.1` | Apache-2.0 | Vector UI icons |
| Miuix UI / Icons / Blur / Shader | `top.yukonga.miuix.kmp:miuix-*-android` | `0.9.3` | Apache-2.0 | Blur & shader helpers |
| MaterialKolor | `com.materialkolor:material-kolor` | `5.0.1` | MIT | Dynamic color utilities |
| Coil 3 (Core / Compose / GIF) | `io.coil-kt.coil3:coil*` | `3.6.2` | Apache-2.0 | Local image/GIF rendering |
| Kotlinx Serialization (JSON/PB) | `org.jetbrains.kotlinx:kotlinx-serialization-*` | `1.11.0` | Apache-2.0 | Local JSON/Protobuf parsing |
| Google Protobuf JavaLite | `com.google.protobuf:protobuf-javalite` | `4.36.1` | BSD-3-Clause | WeChat protobuf models |
| Fastjson2 | `com.alibaba.fastjson2:fastjson2` | `2.0.65` | Apache-2.0 | JSON parsing |
| Tencent MMKV | `com.tencent:mmkv` | `2.4.2` | BSD-3-Clause | Local preference storage |
| DexKit | `org.luckypray:dexkit` | `2.2.0` | AGPL-3.0 / LGPL-3.0 | Offline DEX signature resolution |
| Dexmaker | `com.linkedin.dexmaker:dexmaker` | `2.28.6` | Apache-2.0 | Dynamic proxy generation |
| HiddenApiBypass | `org.lsposed.hiddenapibypass:hiddenapibypass` | `6.1` | Apache-2.0 | Android hidden API access |
| libsu Core | `com.github.topjohnwu.libsu:core` | `6.0.0` | Apache-2.0 | Root shell management |
| LibXposed API / Service | `io.github.libxposed:api` / `service` | `102.0.0` | Apache-2.0 | Modern Xposed API (compileOnly/service) |
| Legacy Xposed API | `de.robv.android.xposed:api` | `82` | Apache-2.0 | Legacy Xposed API (compileOnly) |
| AboutLibraries | `com.mikepenz:aboutlibraries-*` | `15.2.0` | Apache-2.0 | Open-source license viewer |

## 2. Internal & Forked Local Modules (`libs/`)

| Module | Path | License | Notes |
| --- | --- | --- | --- |
| BeanShell Fork | `libs/common/bsh/` | Apache-2.0 | AST snapshot parser (hardened deserialization allow-list) |
| Reflekt | `libs/common/reflekt/` | MIT / Apache-2.0 | Kotlin reflection utility |
| Annotation Scanner | `libs/common/annotation-scanner/` | GPL-3.0 | KSP `@Feature` compile-time registry |
| LibXposed API Stubs | `libs/common/libxposed-api/` | Apache-2.0 | compileOnly stubs |
| WeChat/Android Stubs | `libs/common/stubs/` | GPL-3.0 | compileOnly type stubs |

## 3. Native Rust Crates (`wekit-native` & `wekite-zygisk`)

> **Network Audit Confirmation**: Neither native library links any HTTP, TLS, socket, or networking crate.

### `app/src/main/rust/wekit-native` (`libwekit_native.so`)
| Crate | Version | Purpose |
| --- | --- | --- |
| `jni` | `0.22` | JNI bridge |
| `libc` | `0.2` | POSIX/Android C bindings |
| `silk-v3-sys` | local (`third_party/silk-v3-sys`) | Local SILK v3 voice codec bindings |
| `symphonia` | `0.6` | Local audio decoding (AAC/FLAC/MP3/OGG/PCM/WAV) |
| `mp3lame-encoder` | `0.2` | Local MP3 encoding |
| `anyhow` | `1` | Error handling |
| `sha2` | `0.11` | Local SHA-256 hashing |
| `flate2` | `1` | Local deflate compression |
| `rasterlottie` | `0.2` | Local Lottie rendering |
| `gif` | `0.14` | Local GIF encoding/decoding |
| `webm-iterable` | `0.6` | Local WebM parsing |

### `wekite-zygisk/native` (`libwekite_zygisk.so`)
| Crate | Version | Purpose |
| --- | --- | --- |
| `libc` | `0.2` | Android bionic/Zygisk C ABI |
| `jni` | `0.22` | JNI loader bridge |

## 4. Build & Test Toolchain (Non-Runtime)

- Android Gradle Plugin `9.3.0`, Gradle `9.7.1`, Kotlin `2.4.20`, KSP `2.3.12`, KotlinPoet `2.3.0`, Lombok `1.18.48`
- JUnit Jupiter `6.1.3` (unit testing only)
- JDK `21.0.8`, Rust `1.98.1` GNU, Android NDK `30.0.14904198`
