# Escareal WeChat `v1.1.0` 测试与兼容性验证报告

- **测试日期**：2026-12-04
- **测试产物**：
  - 正式签名 Release APK：`dist/Escareal-WeChat-1.1.0-standard-release.apk`（R8 压缩优化，v3 正式签名）
  - 正式统一 Root ZIP：`dist/Escareal-WeChat-1.1.0-zygisk.zip`
- **实测虚拟机环境**：Android 14 虚拟机 `emulator-5554`（AVD `dy_test`，Magisk 26.4 + Zygisk + Vector v2.2，ARM64 ABI 翻译）

> **诚实性声明**：本报告严格区分 **已实机/虚拟机执行通过** 与 **仅静态审计 / 未实机验证** 项，绝不伪造任何未在真实环境执行的测试通过结论。

---

## 1. 已实际执行并验证通过的测试项

| 测试类别 | 测试项 | 结果 | 实测证据 |
| --- | --- | --- | --- |
| 单元测试 | `:app:testStandardDebugUnitTest` | **通过** | Gradle 9.7.1 + JUnit Jupiter 6.1.3 全部用例通过，0 失败。 |
| 正式构建 | `:app:assembleStandardRelease` + R8 + `lintVitalStandardRelease` | **通过** | 生成 13.7 MB 正式版 APK，RSA 4096 位 v3 签名校验通过。 |
| 自动化安全门禁 | `scripts/security-check.ps1` | **通过** | 签名非 Debug、Manifest 最小权限、全部 `arm64-v8a` `.so` 16KB 对齐（`0x4000`）、DEX 零硬编码 IPv4。 |
| Release APK 安装 | `adb install Escareal-WeChat-1.1.0-standard-release.apk` | **通过** | `Performing Streamed Install / Success`，应用 UID `10196`。 |
| 权限与隐私检查 | `dumpsys package dev.escareal.wechat` | **通过** | 仅请求 `INTERNET`、`ACCESS_NETWORK_STATE` 与内部 `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；零敏感权限、无 `REQUEST_INSTALL_PACKAGES`。 |
| 网络通信监控 | `ss -tunp` + `dumpsys netstats detail`（UID `10196`） | **通过** | 启动 `EscarealHubActivity` 后活跃套接字为 `[]`（0 条连接），无主动点击“检查更新”前零静默流量。 |
| 崩溃与 R8 稳定性 | 冷启动 `EscarealHubActivity` + `logcat -d -b crash` | **通过** | 冷启动 `Status: ok`，`logcat -b crash` 0 崩溃、0 R8 缺失类异常。 |
| 浅色 / 深色 UI 实测 | `cmd uimode night no/yes` 截图核验 | **通过** | R8 正式版在浅色与深色模式下均正常渲染 Apple iOS 26 Liquid Glass 与实时背景模糊，文字与按钮排版无错位。 |
| Root ZIP 安装与校验 | `magisk --install-module Escareal-WeChat-1.1.0-zygisk.zip` | **通过** | Magisk 26.4 全量 `.sha256` 校验通过，自动部署 `zygisk/arm64-v8a.so`、`payload/wekite.apk`、`webroot/` 与伴侣应用。 |
| Root 模块快捷操作 | `sh action.sh` | **通过** | 输出 `Escareal WeChat v1.1.0`、当前目标数并正常拉起控制中心。 |
| Root 模块卸载清理 | `sh uninstall.sh` | **通过** | 退出码 0，彻底清理 `/data/adb/escareal_wechat`（`UNINSTALL_STATE_CLEAN`）。 |
| Shell 语法检查 | Android `/system/bin/sh -n` 扫描全部模块脚本 | **通过** | `customize.sh`、`verify.sh`、`post-fs-data.sh`、`service.sh`、`config.sh`、`action.sh`、`uninstall.sh` 全部 0 语法错误。 |

---

## 2. 明确标注：未实机验证 / 仅静态审计项目

以下项目受限于当前无已登录真实微信 `8.0.80` 账号的真机及多内核环境，**尚未完成实机运行验证**，发布说明中不得宣称“已实机通过”：

| 项目 | 当前状态 | 原因与静态检查依据 |
| --- | --- | --- |
| 真实登录态微信 `8.0.80`（3220）内各项 Hook 回归（防撤回、屏蔽更新、隐藏联系人、美化、主微信+分身 User 999 并发注入） | **未实机验证（仅静态审计 + 单元测试）** | 无真实已登录微信测试机；`StartupAgent.kt` 原始 Zygisk 入口要求 `SDK_INT == 37` + 64 位 + 微信 8.0.80 (3220) 官方签名。 |
| Android 15 / 16 / 17 物理真机实测 | **未实机验证（静态兼容检查通过）** | 已静态验证 `arm64-v8a` `.so` 全部 16KB 对齐（`0x4000`）、`ActivityProxy.kt` 适配 `getTransactionItems()`、`HideContacts.kt` 使用 `RECEIVER_NOT_EXPORTED`、`compileSdk/targetSdk = 37`。 |
| KernelSU / KernelSU Next / APatch / SukiSU Ultra 真实内核刷入 | **未实机验证（脚本规范兼容）** | 模块 ZIP 遵循统一 Magisk/KSU/APatch 规范（含 `webroot/`、`action.sh`、`update.json`、POSIX LF 换行与 `.sha256` 校验），但目前仅在 Magisk 26.4 Zygisk 虚拟机实测，待对应内核真机实测后再升级为“已实测支持”。 |
| 长时间后台耗电 / 24 小时内存泄漏压测 | **未实机验证（静态代码已修复泄漏点）** | 已静态修复 `WeConversationApi` Cursor 泄漏、`DexResolver` Channel 关闭、`FeaturesLoader` 生命周期判断与 `SettingsPager` 协程作用域，且无常驻后台保活服务。 |

---

## 3. 代码库功能范围核对说明

安全与 Bug 审查期间经全库核对，以下 4 类功能**在本开源仓库当前版本中并不存在**，因此无对应代码缺陷可修复（未新增非需求功能）：
1. 好友删除检测（无对应 Feature 类）
2. 面向用户的语音增强功能（`wekit-native` 仅提供 SILK/MP3 本地编解码基础能力）
3. 群聊关键词监控（无对应 Feature 类）
4. 配置/数据云端或加密备份恢复（当前配置均为本机 MMKV 独立持久化）
