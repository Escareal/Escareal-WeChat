# 安装、升级、回滚与卸载说明 — Escareal WeChat `v1.1.0`

本文档涵盖 **统一 Root 模块 ZIP（Zygisk 模式）** 与 **独立安装包 APK（LSPosed / Vector 模式）** 的完整生命周期操作。

---

## 1. 模式选择与环境要求

| 安装方式 | 适用框架 | 系统与架构要求 | 宿主说明 |
| --- | --- | --- | --- |
| **统一 Root 模块 ZIP** (`Escareal-WeChat-1.1.0-zygisk.zip`) | Magisk（已开启 Zygisk）、KernelSU / KernelSU Next（搭配 ZygiskNext / ReZygisk）、APatch / SukiSU Ultra（搭配 Zygisk 模块） | Android 9+ (`minSdk 28`)，`arm64-v8a` / `armeabi-v7a`（Zygisk 注入入口当前按上游原生策略要求 64 位环境 + 微信 `8.0.80` / `3220` 与官方签名） | 内置伴侣应用、WebUI 目标管理与原生隐藏机制 |
| **独立安装包 APK** (`Escareal-WeChat-1.1.0-standard-release.apk`) | LSPosed / Vector（Xposed API 51+ / LibXposed） | Android 9+ (`minSdk 28`)，`arm64-v8a` / `armeabi-v7a` | 需在 LSPosed/Vector 管理器中勾选微信（主应用或分身用户） |

> **安全校验提醒**：安装前请务必核对 `SHA256SUMS.txt` 中的 SHA-256 校验值与 APK 正式签名证书 SHA-256 指纹。

---

## 2. 首次安装

### 方式 A：统一 Root 模块 ZIP（推荐）
1. 从 GitHub Releases 下载 `Escareal-WeChat-1.1.0-zygisk.zip`。
2. 打开 Root 管理器（Magisk / KernelSU / KernelSU Next / APatch / SukiSU Ultra）→ **模块** → **从本地安装** → 选择该 ZIP。
3. 安装脚本会自动执行：
   - 全量 `.sha256` 完整性校验（任何文件篡改均会中止安装）；
   - 提取原生 `libwekite_zygisk.so`、28 个 DEX 负载与 WebUI；
   - 安装伴侣应用 `dev.escareal.wechat`。
4. **重启设备**使 Zygisk 模块生效。
5. 重启后可在 Root 管理器中点击模块的 **WebUI** 或 **操作（`action.sh`）** 按钮，或直接打开桌面上的 **Escareal WeChat** 管理界面，勾选主微信或分身用户（如 User 999）并重启微信。

### 方式 B：独立安装包 APK（LSPosed / Vector）
1. 从 GitHub Releases 下载 `Escareal-WeChat-1.1.0-standard-release.apk`。
2. 直接安装 APK（若此前安装过早期 Debug 签名测试版，需先卸载旧 Debug 版再安装正式签名版）。
3. 打开 LSPosed / Vector 管理器 → 启用 **Escareal WeChat** → 在作用域中勾选 **微信（`com.tencent.mm`）**（如需支持分身，请同时勾选对应工作资料/分身用户的微信）。
4. 强行停止并重新启动微信，在微信“我 -> 设置”中即可进入 **Escareal WeChat** 内置设置页。

---

## 3. 升级指南

- **同签名正式版覆盖升级**：
  - Root ZIP：直接在 Root 管理器刷入新版本 ZIP 并重启设备，脚本会自动检测版本升级并保留 `/data/adb/escareal_wechat/injection-targets.tsv` 配置。
  - 独立 APK：直接覆盖安装新版本 APK，或通过应用内“设置 -> 检查更新”手动确认下载更新。
- **从早期 Debug 签名版升级至 `v1.1.0` 正式签名版**：
  - 由于正式版切换为 4096 位 RSA Release 签名，Android 系统不允许不同签名直接覆盖安装。
  - 请先卸载旧 Debug 版伴侣应用（Root 模块用户直接刷入新 ZIP 前先执行 `pm uninstall dev.escareal.wechat`），再安装正式版；微信宿主内的独立 MMKV 配置目录不受卸载伴侣应用影响。

---

## 4. 回滚（降级）指南

- **Root ZIP 回滚**：
  - 在 Root 管理器中直接刷入旧版 ZIP（脚本支持自动识别 `Rolling back Escareal WeChat` 并执行 `pm install -r -d` 降级伴侣应用，同时保留目标白名单配置），然后重启设备。
- **独立 APK 回滚**：
  - 若需要降级到旧版本，建议先备份配置，再卸载当前 APK 后安装目标旧版 APK（或使用 `adb install -r -d <old.apk>`）。

---

## 5. 彻底卸载

### Root 模块卸载
1. 在 Root 管理器中点击 **移除** `Escareal WeChat` 模块并重启设备。
2. `uninstall.sh` 会自动清理 `/data/adb/escareal_wechat` 运行时状态目录；伴侣应用 `dev.escareal.wechat` 可在系统应用管理中卸载。

### 独立 APK 卸载
1. 在 LSPosed / Vector 管理器中取消勾选 **Escareal WeChat**。
2. 在系统设置中卸载 `Escareal WeChat` (`dev.escareal.wechat`)。
3. 强行停止并重新启动微信即可恢复原始未注入状态。
