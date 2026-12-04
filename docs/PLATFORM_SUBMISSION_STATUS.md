# Escareal WeChat — 多平台正式发布与兼容状态追踪

更新时间：2026-12-04（正式不可变签名版 `v1.1.1` / `versionCode 9`）

---

## 1. 统一正式发行物与校验（唯一源码、唯一版本、正式签名、Immutable Release）

- **GitHub Release 标签**：`v1.1.1`（`https://github.com/Escareal/Escareal-WeChat/releases/tag/v1.1.1`，`immutable = true`）
- **正式独立 APK（LSPosed / Vector / Obtainium / IzzyOnDroid）**：
  - 文件名：`Escareal-WeChat-1.1.1-standard-release.apk`（`13,882,811` 字节，R8 压缩优化）
  - SHA-256：`0434abef5cf443d17694b35370c5fc11a7e5e626c984b2824329af5c346a53bd`
  - 签名验证：`apksigner verify` 通过（APK Signature Scheme v3: `true`，v1: `false`，RSA 4096-bit，`CN=Escareal`）
  - 签名证书 SHA-256 指纹：`268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`
- **统一 Root 模块 ZIP（Zygisk 模式）**：
  - 文件名：`Escareal-WeChat-1.1.1-zygisk.zip`（`14,263,527` 字节）
  - SHA-256：`59d48c842a785a75582946fc7904910b40e5a8470dc384a2ef6994bed3a036a2`
- **校验清单与在线元数据**：
  - `dist/SHA256SUMS.txt`
  - `dist/update-manifest.json`（应用内更新清单，已含正式 APK SHA-256 与证书指纹）
  - `update.json`（Root 管理器在线更新清单）
  - `mmrl/config.json`、`mmrl/json/modules.json`（MMRL 兼容仓库）

---

## 2. 平台兼容实测与发布状态总览（诚实标注原则）

> 未经对应内核或真机实际刷入测试的平台，均明确标注为 **“脚本规范兼容 / 待对应内核真机实测”**，不提前宣称“已实测支持”。

| 目标平台 | 兼容实测状态 | 发布 / 提交状态 | 需要用户确认或执行的操作 |
| --- | --- | --- | --- |
| **GitHub Releases** | **已上线（Immutable `v1.1.1`）** | 已发布正式签名 APK、统一 Root ZIP、`SHA256SUMS.txt`、`update-manifest.json`、`update.json` | 已完成 |
| **MMRL（官方仓库直连）** | **已上线并同步 `v1.1.1`** | `mmrl/config.json` 与 `mmrl/json/modules.json` 实测 HTTP 200 | 已完成 |
| **Obtainium** | **已上线（免审核）** | `README.md` 已补充直连 `https://github.com/Escareal/Escareal-WeChat` 订阅说明 | 已完成 |
| **Magisk Alt Repo** | **已同步 `v1.1.1` 审核中** | `Magisk-Modules-Alt-Repo/submission#874` 已追加 `v1.1.1` 不可变发布校验信息 | 等待仓库维护者合并 |
| **KernelSU Next** | **已同步 `v1.1.1` 审核中** | `KernelSU-Next/KernelSU-Next-Modules-Repo#35` 已追加 `v1.1.1` 不可变发布校验信息 | 等待仓库维护者合并 |
| **KernelSU 官方门户** | **技术预检 100% 通过（0 错误）** | 服务端账号风控拦截（`account-too-new`：要求提交者 GitHub 账号注册满 365 天，`Escareal` 注册于 2026-12-01） | 如需上架，可将注册满 1 年的 GitHub 账号加为仓库 Admin 后在 `developers.kernelsu.org` 点击提交 |
| **IzzyOnDroid** | **正在提交 / 待 GitLab 登录** | 仓库内已备齐 `fastlane/metadata/android/` 元数据与截图 | 在 GitLab `IzzyOnDroid/repo` 提交正式版 `v1.1.1` Issue |
| **APatch** | **脚本规范兼容 / 待 APatch 真机内核实测** | ZIP 已遵循 APatch + ZygiskNext / ReZygisk 模块规范（含 `webroot/`、`action.sh`、`update.json`） | 完成 APatch 真机实测后，可向 APatch 社区模块索引或直接通过 `update.json` / MMRL 分发 |
| **SukiSU Ultra** | **脚本规范兼容 / 待 SukiSU Ultra 真机内核实测** | ZIP 已遵循 KSU/SukiSU 模块规范（含 `webroot/`、`action.sh`、`update.json`） | 完成 SukiSU Ultra 真机实测后，通过其模块索引或 MMRL 仓库分发 |
| **Androidacy (AMMR)** | **暂缓提交（待用户审核授权条款）** | **未提交 / 未代为接受任何协议** | 请先审阅下方第 3 节条款风险提示；若您确认接受条款，再由您亲自登录 https://www.androidacy.com/modules-repo/ 完成人机验证与提交 |

---

## 3. Androidacy (AMMR) 授权条款审核结论（重要）

在提交前已审阅 Androidacy Terms of Service、Module Repository Policy 与 Contribution License Policy 的公开摘要（详见 https://www.androidacy.com ）：

1. **分发与镜像授权**：开发者保留原始代码版权，但提交模块至 Androidacy 仓库即授予 Androidacy 托管、镜像分发以及为适配其管理器（AMM）而进行格式/兼容性调整的权利。
2. **平台单方下架权**：Androidacy 保留随时拒绝、下架或移除模块的权利，且按“现状（as-is）”提供托管服务。
3. **英文文档要求**：要求提供清晰的英文 `README.md`、完整开源归属声明与持续维护承诺。
4. **本次处理原则**：因涉及第三方平台分发授权及独立账号/人机验证，**本次未擅自接受任何不可撤销或长期第三方协议**。请您亲自审阅官方最新条款并决定是否上架。

---

## 4. 人工登录平台即拷即用提交信息（正式签名版 `v1.1.0`）

- **Module ID**: `escareal_wechat`
- **Module Name**: `Escareal WeChat`
- **Author**: `Escareal`
- **License**: `GPL-3.0`
- **Repository**: `https://github.com/Escareal/Escareal-WeChat`
- **Release ZIP**: `https://github.com/Escareal/Escareal-WeChat/releases/download/v1.1.0/Escareal-WeChat-1.1.0-zygisk.zip`
- **Release APK**: `https://github.com/Escareal/Escareal-WeChat/releases/download/v1.1.0/Escareal-WeChat-1.1.0-standard-release.apk`
- **Update JSON**: `https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/update.json`
- **Release ZIP SHA-256**: `6349e6bb1f121afab66a7d610610d606040c910fa9a133b3dd6b099e3dad7fce`
- **Release APK SHA-256**: `59305d2d5f8f6a83edeb81b2580c2b767a19a5a1fa4aeadc9f2443dd4203f534`
- **APK Signer SHA-256**: `268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`
