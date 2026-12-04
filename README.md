# Escareal WeChat

轻量级开源微信增强模块 — iOS 26 风格液态玻璃原生 UI · 本地配置 · 支持 LSPosed / Vector / Zygisk 与多用户分身独立管理。

> 完全免费开源，遵循 **GNU GPL v3.0** 协议，严禁任何形式的倒卖或二次打包收费。

---

## ✨ 项目特点

- **iOS 26 风格液态玻璃原生界面**：基于 Android 原生硬件加速 `GraphicsLayer` 实时背景捕获与单 Pass AGSL `RuntimeShader`，实现实时背景模糊、SDF 边缘折射、低功耗 3 采样 RGB 色散、动态双弧镜面高光与触摸弹性形变，浅色/深色模式均保持真实玻璃通透感。
- **全功能独立开关与「?」说明**：每个功能均可单独启用或关闭；点击功能旁的「?」可直接查看重点说明，带风控提示的功能会给出明确提醒，需重启生效的项会在切换后提示。
- **主微信与分身独立管理**：按 Android User ID 区分主微信（User 0）与多用户 / ColorOS 应用分身（User 999），分别展示安装状态、模块开关与真实注入状态，支持独立开关与独立配置。
- **纯本地、零遥测**：所有开关与媒体配置仅保存在本地，不收集账号信息、聊天记录或使用统计；唯一主动联网行为是你在设置中手动点击「版本与检查更新」时只读访问 GitHub Releases。
- **多 Root 方案兼容**：模块安装脚本适配 Magisk、KernelSU、KernelSU Next、SukiSU、APatch 等主流 Root 方案（具体以设备实测为准）。

---

## 🧩 核心功能概览

当前源码包含 **71 个 `@Feature` 功能与底层 API 模块**，用户可见功能按以下分类组织：

### 聊天增强
- **防撤回**：拦截对方撤回的消息，并以液态玻璃胶囊样式展示撤回提示。
- **左滑引用消息**：聊天列表内左滑消息快速引用回复。
- **自动启用发送原图**：发送图片/媒体时自动勾选原图。
- **禁止上传正在输入状态**：避免向对方显示“对方正在输入…”。
- **显示群成员身份**：在群聊中标注群主、管理员与普通成员身份。
- **沉浸式聊天 / 悬浮顶栏与底栏 / 半屏相册选择器**：优化聊天输入与选图交互体验。

### 界面美化
- **美化首页底部导航栏**：默认提供 iOS 风格液态玻璃悬浮导航栏，支持模糊半径与外观调节。
- **自定义背景与启动动画**：支持为首页与聊天界面设置静态图、GIF、动态视频、实况（单次播放，重新进入时再次播放）、系统壁纸（含 Wallpaper Engine 透传），并支持导入自定义微信启动动画。
- **消息时间增强**：保留清晰日期与精确发送时间显示。
- **隐藏对话列表分割线**：让首页消息列表更简洁。

### 朋友圈与内容净化
- **朋友圈防撤回 / 朋友圈评论防撤回**：拦截删除动态与评论并添加标记。
- **去除广告**：支持拦截朋友圈广告、公众号与文章广告、小程序开屏/视频广告与跳过激励广告。
- **自动刷新 / 自动点赞**：按需开启的朋友圈辅助能力。

### 小程序与通知
- **通知栏快捷回复优化**：修复通知栏直接回复后持续转圈的问题。
- **小程序辅助**：去除小程序菜单限制、伪装宿主版本、跳过启动页（实验性）。

### 系统与隐私
- **反检测与数据保护**：禁止微信检测 Xposed、隐藏模块应用（实验性）、阻止微信清理模块数据。
- **省电模式 / 移除二维码扫描限制 / 修复文件预览状态栏**。
- **微信多实例管理**：独立管理主微信与分身开关、一键清除配置并重置 DEX 适配缓存（附一键重启微信）。

> ⚠️ **风险提示**：涉及反检测、跳过广告、伪装版本、自动交互等功能存在触发平台风控的可能，请结合自身需求谨慎开启。

---

## 📲 安装与使用说明

### 1. 环境要求
- Android 9（API 28）及以上设备（当前主要面向微信 `8.0.80` / versionCode `3220` 进行适配）。
- 已安装 Root 方案（Magisk / KernelSU / KernelSU Next / SukiSU / APatch）及 Xposed 框架（LSPosed / Vector v2.2）或 Zygisk 环境。

### 2. 安装方式一：统一 Root 模块 ZIP（Magisk / KernelSU / KernelSU Next / APatch / SukiSU）
1. 前往 [Releases](https://github.com/Escareal/Escareal-WeChat/releases/latest) 下载 `Escareal-WeChat-<version>-zygisk.zip`。
2. 在 **Magisk（开启 Zygisk）/ KernelSU / KernelSU Next / APatch / SukiSU**（配合 ZygiskNext 或 ReZygisk）中直接刷入 ZIP 并重启。
3. 支持通过模块 **WebUI** 或 **Action** 按钮管理主微信（User 0）与分身微信（User 999）的注入开关，且内置 `updateJson` 支持管理器内在线更新。
4. **MMRL 用户**可直接添加官方兼容仓库地址：
   ```text
   https://raw.githubusercontent.com/Escareal/Escareal-WeChat/main/mmrl/
   ```

### 3. 安装方式二：独立 APK（LSPosed / Vector / Obtainium）
1. 前往 [Releases](https://github.com/Escareal/Escareal-WeChat/releases/latest) 下载最新正式签名 APK（`Escareal-WeChat-<version>-standard-release.apk`）并安装。
2. **Obtainium 用户**可直接添加仓库 URL `https://github.com/Escareal/Escareal-WeChat`（匹配资产 `standard-release.apk`）自动追踪正式签名更新。
3. 打开 **LSPosed / Vector** → 启用 **Escareal WeChat** 模块 → 在作用域中勾选 **微信（`com.tencent.mm`）**。
4. 强行停止并重新打开微信，在微信右上角 **`+` 菜单** 或 **设置** 中即可进入 **Escareal WeChat** 设置页。

> 安全审计、SBOM 与完整安装/升级/回滚文档：[SECURITY_AUDIT_REPORT.md](docs/SECURITY_AUDIT_REPORT.md) · [SBOM.md](docs/SBOM.md) · [INSTALL_GUIDE.md](docs/INSTALL_GUIDE.md)

### 4. ColorOS 分身（User 999）与 Vector v2.2 配置说明
由于 ColorOS 对 999 分身用户做了系统级隐藏，Vector v2.2 图形界面可能不会直接显示分身微信。如需同时启用主微信与分身，请在 Root 终端执行：

```sh
su -c "pm install-existing --user 999 dev.escareal.wechat"
su -c "/data/adb/modules/zygisk_vector/cli scope add dev.escareal.wechat com.tencent.mm/0 com.tencent.mm/999"
su -c "/data/adb/modules/zygisk_vector/cli scope ls dev.escareal.wechat"
```

确认输出同时包含 `com.tencent.mm  0` 和 `com.tencent.mm  999` 后，**重启一次手机**即可双双注入生效。

---

## 🛠️ 从源码构建

- 环境要求：JDK 21、Android SDK（`compileSdk = 37`）、Rust（如需重新编译原生 `.so`，需配置 `aarch64-linux-android` 与 `armv7-linux-androideabi` 目标及对应 NDK）。
- 注意：**Gradle 不会自动编译 Rust 原生库**，若修改了 `app/src/main/rust/`，需通过 `xtask` 重新构建原生库；仅修改 Kotlin/Compose 代码可直接运行：
  ```bash
  ./gradlew :app:testStandardDebugUnitTest :app:assembleStandardDebug
  ```

---

## 💬 问题反馈与交流

- **提交 Bug / 功能建议 / 使用交流**：请直接加入官方交流 QQ 群 **`1127855728`**。
- 反馈问题时建议附上：机型与系统版本、Root/框架版本（如 Vector 2.2 / KernelSU Next）、微信版本号及复现步骤。

---

## 📄 开源协议

本项目由 **Escareal** 维护，基于 [GNU General Public License v3.0](LICENSE) 开源发布。使用、修改与再分发请遵守 GPL-3.0 协议。
