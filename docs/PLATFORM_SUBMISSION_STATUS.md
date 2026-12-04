# Escareal WeChat — 多平台分发与上架状态追踪

更新时间：2026-12-04（对应发布版本 `v1.1.0` / `versionCode 8`）

## 1. 交付产物与校验（GitHub Release `v1.1.0`）

- Release 页面：https://github.com/Escareal/Escareal-WeChat/releases/tag/v1.1.0
- 统一 Root 模块 ZIP（适配 Magisk / KernelSU / KernelSU Next / APatch / SukiSU）：
  - 文件：`Escareal-WeChat-1.1.0-zygisk.zip`（89,091,651 字节）
  - SHA-256：`2c1dd1a8f5b46aabcfc461cb85497d12540bd731abbece2e66e6a00eedb271a4`
- 独立安装包（LSPosed / Vector）：
  - 文件：`Escareal-WeChat-1.1.0-standard-debug.apk`（88,699,516 字节）
  - SHA-256：`325e64dc81e84f1335dabcc80d0df137989eee9c874348da24ae3a68ff83c95e`
  - 签名验证：`apksigner verify` 通过（APK Signature Scheme v2: `true`）
- 在线更新清单：
  - Root 管理器 `updateJson`：https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/update.json
  - MMRL 兼容仓库：https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/mmrl/
- 自动化构建脚本：[scripts/build-root-module.ps1](../scripts/build-root-module.ps1)

---

## 2. 真机虚拟机（`emulator-5554`，Android 14 + Magisk 26.4 Zygisk）生命周期实测

| 测试项 | 结果 | 验证详情 |
| --- | --- | --- |
| 首次安装（`v1.0.9-test` / code 7） | **通过** | `magisk --install-module` 全量 SHA-256 校验通过，自动提取 `zygisk/arm64-v8a.so`、28 个 `classes*.dex` + `dex.list`、`webroot/` 并同步伴侣应用 |
| 热升级（`v1.0.9-test -> v1.1.0`） | **通过** | 识别 `Upgrading Escareal WeChat: v1.0.9-test -> v1.1.0`，`module.prop` 升级至 code 8 |
| `action.sh` 快捷入口 | **通过** | 输出版本号与已启用目标数，成功拉起 `EscarealHubActivity` |
| 回滚降级（`v1.1.0 -> v1.0.9-test`） | **通过** | 识别 `Rolling back Escareal WeChat: v1.1.0 -> v1.0.9-test`，`pm install -r -d` 降级成功，完整保留 `/data/adb/escareal_wechat/injection-targets.tsv` |
| 卸载清理（`uninstall.sh`） | **通过** | 退出码 0，彻底清理 `/data/adb/escareal_wechat`（`UNINSTALL_STATE_CLEAN`） |
| Shell 语法检查（Android `/system/bin/sh -n`） | **通过** | `customize.sh`、`verify.sh`、`post-fs-data.sh`、`service.sh`、`config.sh`、`action.sh`、`uninstall.sh` 全部 0 语法错误 |

---

## 3. 各平台上架状态总览

| 平台 | 当前状态 | 链接 / 说明 |
| --- | --- | --- |
| **MMRL（官方兼容仓库直连）** | **已通过 / 已上线** | 仓库地址 `https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/mmrl/`（已实测 HTTP 200：`config.json`、`json/modules.json` 均在线可用） |
| **Magisk Modules Alt Repo** | **已提交，待审核** | https://github.com/Magisk-Modules-Alt-Repo/submission/issues/874 |
| **KernelSU Next Modules Repo** | **已提交 PR，待审核** | https://github.com/KernelSU-Next/KernelSU-Next-Modules-Repo/pull/35 |
| **KernelSU Modules Repo** | **待人工网页提交** | 官方 GitHub `KernelSU-Modules-Repo/submission` 已归档只读（403），需在官方门户 https://modules.kernelsu.org/submission 登录后粘贴下方材料提交 |
| **Androidacy (AMMR)** | **待人工网页提交** | 需 Androidacy 独立账号登录与人机验证（https://www.androidacy.com/modules-repo/），下方已备齐完整提交表单内容 |
| **IzzyOnDroid** | **待人工 GitLab 提交** | Fastlane 元数据（`fastlane/metadata/android/{zh-CN,en-US}/` + 4 张截图 + changelog）已推送到 `main`，需用 GitLab 账号在 https://gitlab.com/IzzyOnDroid/repo/-/issues/new 提交下方模板 |

---

## 4. 待人工登录平台的即拷即用提交模板

### A. KernelSU 官方门户（https://modules.kernelsu.org/submission）
- **Module ID**: `escareal_wechat`
- **Module Name**: `Escareal WeChat`
- **Author**: `Escareal`
- **License**: `GPL-3.0`
- **Repository**: `https://github.com/Escareal/Escareal-WeChat`
- **Release ZIP**: `https://github.com/Escareal/Escareal-WeChat/releases/download/v1.1.0/Escareal-WeChat-1.1.0-zygisk.zip`
- **Update JSON**: `https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/update.json`
- **Description**: `Open-source (GPL-3.0) WeChat enhancement module with Apple iOS 26 Liquid Glass native UI, multi-user/clone independent management, WebUI target control, and unified Zygisk Root module support.`

### B. Androidacy Module Manager（https://www.androidacy.com/modules-repo/）
- **Module ID**: `escareal_wechat`
- **Name**: `Escareal WeChat`
- **Author**: `Escareal`
- **License**: `GPL-3.0`
- **Source & Homepage**: `https://github.com/Escareal/Escareal-WeChat`
- **Update JSON**: `https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/update.json`
- **Download URL**: `https://github.com/Escareal/Escareal-WeChat/releases/download/v1.1.0/Escareal-WeChat-1.1.0-zygisk.zip`
- **Compatibility**: Android 9+ (API 28+), arm64-v8a / armeabi-v7a, Magisk / KernelSU / KernelSU Next / APatch / SukiSU (Zygisk).

### C. IzzyOnDroid（https://gitlab.com/IzzyOnDroid/repo/-/issues/new）
- **Title**: `Add Escareal WeChat (dev.escareal.wechat)`
- **Body**:
```markdown
- **App Name**: Escareal WeChat
- **Package Name**: `dev.escareal.wechat`
- **License**: GPL-3.0
- **Source Code**: https://github.com/Escareal/Escareal-WeChat
- **Releases**: https://github.com/Escareal/Escareal-WeChat/releases
- **APK Asset**: `Escareal-WeChat-1.1.0-standard-debug.apk` (standalone LSPosed / Vector Xposed module)
- **Fastlane Metadata**: Included in repo under `fastlane/metadata/android/{en-US,zh-CN}/` (title, descriptions, changelogs, phoneScreenshots).
- **Anti-Features**: None (100% local, zero telemetry, no ads, no tracking).
```
