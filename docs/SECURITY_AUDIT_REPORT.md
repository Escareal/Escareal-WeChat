# Escareal WeChat `v1.1.0` 正式发布前全面安全审计与二次复审报告

- **审计对象**：`Escareal-WeChat`（`applicationId = dev.escareal.wechat`，内部命名空间 `com.github.wekite`，模块 ID `escareal_wechat`，版本 `1.1.0` / `versionCode 8`）
- **审计范围**：Kotlin / Java 源码、Rust 原生库（`app/src/main/rust/wekit-native`、`wekite-zygisk/native`）、Root 模块 Shell 脚本与 WebUI、Gradle 依赖与本地模块、最终正式签名 Release APK（`Escareal-WeChat-1.1.0-standard-release.apk`）及统一 Root ZIP（`Escareal-WeChat-1.1.0-zygisk.zip`）
- **审计日期**：2026-12-04
- **总体结论**：**通过正式发布安全门槛（0 严重 / 0 未修复高危 / 0 恶意后门或遥测）**

---

## 1. 十项核心安全维度审计结论

| # | 审计维度 | 结论 | 代码位置与二进制证据 |
| --- | --- | --- | --- |
| 1 | 木马、病毒、恶意代码、后门、远程控制 | **干净** | 全仓库静态扫描 + Release APK DEX/SO 扫描均无远程指令执行、无反连 Shell、无动态下发可执行载荷逻辑。 |
| 2 | 作者服务器通信、隐蔽请求、遥测、数据上传 | **干净** | 无任何作者私有服务器、无分析 SDK、无崩溃上报。VM 实测 `EscarealHubActivity` 启动后活跃套接字 `0`、非主动流量 `0 B`。 |
| 3 | 微信聊天记录、联系人、凭证、文件与设备信息 | **本地受控** | 仅在微信宿主内本地执行用户启用的功能 Hook，不向任何外部主机上传聊天记录、联系人、凭证或设备指纹。 |
| 4 | 未经授权的数据库访问 / 跨应用数据读取 | **已加固（修复 H-1、M-3）** | `WeDatabaseApi.kt` 隐藏原始 `db` 字段，所有读写/事务及 `HideContactsSql.kt` 均强制经过 `WeChatDatabaseGate` 守卫，查询全面参数化（`?` 绑定参数）。 |
| 5 | Root 权限滥用、任意 Shell 执行、持久化 | **已加固（修复 M-4）** | `DexCacheManager.kt` 清理多用户缓存前强制校验纯数字 UID、`[ ! -L ]` 非软链接与 `cd -P`/`pwd -P` 物理路径；`InstanceControl` 使用 `su "$owner"` 降权操作；Root 脚本全部通过 `verify.sh` `.sha256` 校验。 |
| 6 | 动态代码加载、可疑原生库、隐藏执行逻辑 | **合法受控（已保留原生机制）** | 见第 2 节原生库隐藏与模块加载调用链审查；`BshSnapshotDecompiler.kt` 反序列化白名单已收窄，禁用 `java.lang.invoke.*` 与危险 `bsh.*` 执行类（修复 L-1）。 |
| 7 | 日志泄露 Token、凭证、聊天内容、个人信息 | **受控** | `WeLogger.kt:438-468` 运行时统一脱敏（Token/Cookie/Secret/手机号/敏感标识），文件日志默认关闭且仅限应用私有目录。 |
| 8 | 第三方依赖漏洞与不明来源二进制 | **已盘点** | 详见 [SBOM.md](./SBOM.md)。`wekit-native` 与 `wekite-zygisk` Rust 依赖均不含任何网络/HTTP/Socket crate。 |
| 9 | 外部网络请求、域名、IP、下载与更新机制 | **已加固（修复 H-2、M-1）** | Release APK DEX 中 `0` 个硬编码公网 IPv4 地址。更新机制（`UpdateManifest.kt`）仅在用户手动点击“检查更新”时触发，**优先直连 GitHub 官方 HTTPS**，国内 HTTPS 代理仅作降级兜底，并校验 SHA-256 与签名证书指纹。 |
| 10 | 不必要权限、后台服务、耗电行为 | **已加固** | Release APK 已移除 `REQUEST_INSTALL_PACKAGES`，仅保留 `INTERNET`、`ACCESS_NETWORK_STATE` 及 AndroidX 内部 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；无常驻后台保活服务。 |

---

## 2. 必须保留的底层机制调用链审查（未做任何删改）

按照发布要求，以下原生机制**完整保留，未修改一行源码或二进制**（`git diff --stat -- wekite-zygisk/native app/src/main/jniLibs app/src/main/java/com/github/wekite/loader/startup/StartupAgent.kt` 为空）：

1. **Zygisk 注入与原生库隐藏（`wekite-zygisk/native/` -> `libwekite_zygisk.so`）**：
   - 依赖仅含 `libc` 与 `jni`（零网络能力）。
   - 安装时通过 `customize.sh` + `verify.sh` 校验 `.sha256` 后部署至 `zygisk/arm64-v8a.so`（与 `armeabi-v7a.so`），按 `/data/adb/escareal_wechat/injection-targets.tsv` 白名单仅针对目标微信进程（支持主用户 0 与多用户分身如 User 999）按需加载 payload DEX 并执行原生隐藏。
2. **音频/媒体本地处理原生库（`app/src/main/rust/wekit-native/` -> `libwekit_native.so`）**：
   - 仅链接本地编解码/压缩/哈希库（`silk-v3-sys`、`symphonia`、`mp3lame-encoder`、`rasterlottie`、`gif`、`webm-iterable`、`sha2`、`flate2`），零网络能力。
3. **模块加载入口（`StartupAgent.kt`、`assets/xposed_init`）**：
   - 统一经由 `UnifiedEntryPoint.entry()` -> `StartupAgent.startup()` -> `WeLauncher.init()` 启动。
   - **透明说明**：`StartupAgent.kt:53` 当前按原有加载策略对 Zygisk 模式检查 `Build.VERSION.SDK_INT == 37`、64 位进程及微信 `8.0.80`（`versionCode 3220`）官方签名；因禁止擅自改动模块加载逻辑，此约束完整保留并已于安装说明与测试报告中明示。

---

## 3. 本次审计发现与修复清单（共 14 项）

| 编号 | 级别 | 问题描述 | 修复位置 | 修复措施 |
| --- | --- | --- | --- | --- |
| H-1 | 高危 | `WeDatabaseApi` 暴露 `db` 且部分读写/事务方法及 `HideContactsSql` 未检查 `WeChatDatabaseGate` | `WeDatabaseApi.kt`、`HideContactsSql.kt` | `db` 改为 `private`；为 `execStatement`、`transaction`、`getGroupMemberDisplayName`、`getGroupMemberInviter` 及 `HideContactsSql.installWrapperHook` 增加 `WeChatDatabaseGate.denied(...)` 守卫。 |
| H-2 | 高危 | `UpdateActivity` 在 Manifest 中显式 `exported="true"` 且保留了非必要的 `REQUEST_INSTALL_PACKAGES` 权限与 Debug 展示 Activity | `app/src/main/AndroidManifest.xml`、`app/src/debug/AndroidManifest.xml` | 移除 `REQUEST_INSTALL_PACKAGES`；`UpdateActivity` 改为 `android:exported="false"`；将 `Ios26ShowcaseActivity` 移至 `debug` 清单，正式版彻底隔离。 |
| M-1 | 中危 | 更新检查此前优先请求第三方国内镜像前缀，且 `versionName` 缺少字符白名单校验 | `UpdateManifest.kt` | `orderedMirrorPrefixes()` 改为始终优先直连官方 GitHub（`""`），镜像仅作兜底；新增 `^[0-9A-Za-z._+-]{1,40}$` 正则校验。 |
| M-3 | 中危 | `WeDatabaseApi` 多处 SQL 使用字符串拼接 | `WeDatabaseApi.kt` | `getGroupMembers`、`getMessages`、`getMessagesSince`、`getAvatarUrl` 改为 `?` 绑定参数查询。 |
| M-4 | 中危 | `DexCacheManager` Root 清理仅覆盖 User 0 且缺少软链接/物理路径校验 | `DexCacheManager.kt` | 扩展至 `/data/media/*/Android/data/com.tencent.mm/files/escareal_wechat/dex_cache`（主应用 + 全部分身），并增加纯数字 UID、`[ ! -L ]` 及 `cd -P`/`pwd -P` 校验。 |
| L-1 | 低危 | `BshSnapshotDecompiler` 反序列化白名单偏宽（含 `java.lang.invoke.*`） | `BshSnapshotDecompiler.kt` | 收窄至安全 AST/值类型白名单，显式拦截 `bsh.Interpreter`/`NameSpace`/`LHS`/`XThis`。 |
| L-3 | 低危 | `HideContacts` 动态广播未使用 `RECEIVER_NOT_EXPORTED`；`update_file_paths.xml` 路径不一致 | `HideContacts.kt`、`update_file_paths.xml` | 改为 `ContextCompat.registerReceiver(..., RECEIVER_NOT_EXPORTED)`；路径对齐 `escareal_updates/`。 |
| B-1 | Bug | Android 15–17 `ClientTransaction` 移除了旧 `getCallbacks()` 入口 | `ActivityProxy.kt` | 在 `handleExecuteTransaction` 优先适配 `getTransactionItems()`，保留 `getCallbacks()` 向后兼容。 |
| B-2 | Bug | `WeMessageApi.createSimpleMsgInfoAndInsert` 缺少 `coreMessageRead = true` 导致防撤回插入 `msgid` 冲突 | `WeMessageApi.kt` | 补齐 `coreMessageRead = true` 范围声明。 |
| B-3 | Bug | `FeaturesLoader` 清理损坏 DEX 缓存传错 key（`displayName` 而非 `name`）且弹窗缺少 Activity 生命周期保护 | `FeaturesLoader.kt`、`DexResolver.kt` | 修正为 `(item as BaseFeature).name`；增加 `isFinishing || isDestroyed` 检查；`progressChannel.close()` 移入 `finally`。 |
| B-4 | Bug | `AntiMessageRecall` `view.post` 存在列表复用错位风险 | `AntiMessageRecall.kt` | 投递前绑定 `${msgInfo.createTime}:${msgInfo.content.hashCode()}` Tag 校验。 |
| B-5 | Bug | `WeConversationApi` 两处 `rawQuery` `Cursor` 未保证关闭 | `WeConversationApi.kt` | 统一使用 `.use { ... }` 自动释放。 |
| B-6 | Bug | `SettingsPager` 存在脱离组件生命周期的独立 `CoroutineScope` | `SettingsPager.kt` | 改为 `rememberCoroutineScope()` 与直接 `showToast(...)`。 |
| R-1 | 发布安全 | 打包脚本允许默认使用 Debug APK 与 Debug 签名 | `scripts/build-root-module.ps1` | 新增 `-Release` 模式：强制校验 `ESCAREAL_WECHAT_KEYSTORE_FILE` 与 `apksigner` 非 Debug 证书，拒绝未签名或 Debug 签名包。 |

### 已记录的设计说明（非缺陷）
- **`M-2`（`WeDatabaseListenerApi`）**：事件监听框架使用 `coreMessageRead = true` 以便防撤回等核心消息监听及时触发；非核心 SQL 拦截（如 `HideContactsSql`）已单独受 `WeChatDatabaseGate` 约束。

---

## 4. 修复后二次审计验证（最终 Release 产物）

已对最终正式产物运行自动化安全门禁 [scripts/security-check.ps1](../scripts/security-check.ps1)：

- **产物 1**：`dist/Escareal-WeChat-1.1.0-standard-release.apk`（`13,719,047` 字节）
  - SHA-256：`59305d2d5f8f6a83edeb81b2580c2b767a19a5a1fa4aeadc9f2443dd4203f534`
  - 签名验证：`apksigner verify --verbose --print-certs` 通过（APK Signature Scheme v3: `true`，v1: `false`，RSA 4096-bit，`CN=Escareal`）
  - 证书 SHA-256 指纹：`268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`
  - Manifest 校验：无 `REQUEST_INSTALL_PACKAGES`，无 `Ios26ShowcaseActivity` / `LiquidGlassDemoActivity`，`UpdateActivity` `exported="false"`
  - ELF 16KB 对齐校验：全部 `arm64-v8a` `.so`（含 `libwekit_native.so`、`libwekite_zygisk.so`、`libdexkit.so`、`libmmkv.so`、`libandroidx.graphics.path.so`）均为未压缩存储且 `PT_LOAD` 对齐 `0x4000`（Android 15–17 就绪）
  - DEX URL/IP 扫描：`0` 个硬编码公网 IPv4 地址
- **产物 2**：`dist/Escareal-WeChat-1.1.0-zygisk.zip`（`14,099,736` 字节）
  - SHA-256：`6349e6bb1f121afab66a7d610610d606040c910fa9a133b3dd6b099e3dad7fce`
  - 内置全量 `.sha256` 完整性 sidecar 文件，Magisk 26.4 实机刷入全部校验通过。
