# Escareal WeChat — 多平台正式发布与兼容状态追踪

更新时间：2026-12-04（正式签名版 `v1.1.0` / `versionCode 8`）

---

## 1. 统一正式发行物与校验（唯一源码、唯一版本、正式签名）

- **GitHub Release 标签**：`v1.1.0`（`https://github.com/Escareal/Escareal-WeChat/releases/tag/v1.1.0`）
- **正式独立 APK（LSPosed / Vector）**：
  - 文件名：`Escareal-WeChat-1.1.0-standard-release.apk`（`13,719,047` 字节，R8 压缩优化）
  - SHA-256：`59305d2d5f8f6a83edeb81b2580c2b767a19a5a1fa4aeadc9f2443dd4203f534`
  - 签名验证：`apksigner verify` 通过（APK Signature Scheme v3: `true`，v1: `false`，RSA 4096-bit，`CN=Escareal`）
  - 签名证书 SHA-256 指纹：`268174fb57fa379281e0c13efd87033b3a2bdc4d39bb1f38da700f20ae53854b`
- **统一 Root 模块 ZIP（Zygisk 模式）**：
  - 文件名：`Escareal-WeChat-1.1.0-zygisk.zip`（`14,099,736` 字节）
  - SHA-256：`6349e6bb1f121afab66a7d610610d606040c910fa9a133b3dd6b099e3dad7fce`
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
| **GitHub Releases** | **已就绪**（Release APK + Root ZIP + `SHA256SUMS.txt` + `update-manifest.json` 已全部生成） | 待推送标签 `v1.1.0` 并上传正式附件 | 确认后执行 `git push` 与 `gh release` 上传正式签名产物替换旧测试附件 |
| **MMRL（官方仓库直连）** | **已实测通过**（Magisk 26.4 Zygisk VM） | `mmrl/config.json` 与 `mmrl/json/modules.json` 已更新至正式版 | 推送 `main` 分支后即自动同步生效 |
| **Magisk Alt Repo** | **已实测通过**（Android 14 + Magisk 26.4 Zygisk VM） | 已提交（`Magisk-Modules-Alt-Repo/submission#874`），待同步正式版 Release | 更新 GitHub Release 正式产物后，在原 Issue 补充正式版 SHA-256 与审计报告链接 |
| **KernelSU** | **脚本规范兼容 / 待 KernelSU 真机内核实测** | 官方 GitHub 提交仓已归档只读（403），需网页门户提交 | 登录 https://modules.kernelsu.org/submission 粘贴下方模板（建议完成 KSU 真机实测后再正式标称兼容） |
| **KernelSU Next** | **脚本规范兼容 / 待 KernelSU Next 真机内核实测** | 已提交 PR（`KernelSU-Next/KernelSU-Next-Modules-Repo#35`） | 更新 GitHub Release 正式产物后，在 PR 中补充正式签名与测试状态说明 |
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
