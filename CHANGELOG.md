# Changelog

本文件记录 **Escareal WeChat** 各公开发行版本的主要变更。

## [v1.1.0] - 2026-12-04

### 全新 iOS 26 Liquid Glass UI/UX 重构
- 彻底推翻旧版内置与外部设置界面，统一重构为 Apple iOS 26 风格 Liquid Glass 视觉体系（`LiquidGlassV2` V3 AGSL 单 Pass 实时折射、凸透镜放大、3 采样 RGB 色散、双弧 Fresnel 镜面高光与 360° 玻璃细边）。
- 全新独立控制中心（`EscarealHubActivity`）与内置设置（`SettingsActivity`）共享统一组件库：`LiquidGlassScaffold`、`LiquidGlassFloatingDock`（三 Tab 液态水滴 + 独立搜索圆珠）、`LiquidGlassOrbButton`、`LiquidGlassSwitch`、`LiquidGlassSegmentedControl`、`LiquidGlassModal`、`LiquidGlassOptionSheet`。
- 浅色与深色模式全部重构，强化对比度、可访问性语义与动画性能。

### 统一 Root 模块 ZIP 与多平台分发
- 新增统一 Root 模块 ZIP（`Escareal-WeChat-1.1.0-zygisk.zip`），同时适配 **Magisk / KernelSU / KernelSU Next / APatch / SukiSU**，内置 SHA-256 校验、WebUI 注入目标管理、`action.sh` 快捷入口与热升级/回滚支持。
- 完整保留 **LSPosed / Vector** 独立 APK 安装方式（`Escareal-WeChat-1.1.0-standard-debug.apk`）。
- 新增标准 `update.json` 与 **MMRL 兼容仓库**（`mmrl/json/modules.json`），支持一键订阅更新。

### 更新机制优化
- 设置页检查更新后点击下载直接跳转至 GitHub 开源仓库 Releases 页面，不再在微信进程内执行下载与安装跳转，彻底规避分身系统弹窗冲突。

## [v1.0.1] - 2026-12-03

### 视觉与交互升级
- 全新 iOS 26 风格液态玻璃组件库（`LiquidGlassSearchBar` 浮空玻璃胶囊搜索栏、`LiquidGlassButton` 弹性光学按钮、`LiquidGlassIconWell` 同心圆角图标槽、`LiquidGlassBadge` 等宽数字徽章）。
- 详情页返回按钮升级为圆形液态玻璃透镜胶囊，顶栏升级为浮空折射玻璃，设置页底图升级为浅/深双模式多色景深光晕。
- 全面优化浅色与深色模式对比度（WCAG 2.1 自动前景反色、高亮状态文字与键盘焦点轮廓）及无障碍 TalkBack 支持。

### 稳定性与修复
- 同步修复 `CustomBackgroundAndSplash` 的 5 项稳健性问题（后台线程按屏幕分辨率降采样解码防主线程卡顿/OOM、直接子 View 查找防首页与聊天背景层互串、停用时解绑全局布局监听、视频异步准备与错误恢复、支持 GIF/WebP 实况每次重进聊天单次播放）。
- 修复 `UpdateManifest` 解析自动兼容 UTF-8 BOM。
- 同步修复「去广告」分类入口显示、搜索空格过滤与常开功能状态一致性。

## [v1.0.0] - 2026-12-03

### 新增
- 全新 iOS 26 风格液态玻璃（Liquid Glass V2）原生设置界面与悬浮底部导航栏（AGSL 实时背景折射、RGB 微色散、动态双弧镜面高光与触摸弹性形变）。
- 支持首页与聊天自定义背景（静态图 / GIF / 动态视频 / 单次播放实况 / 系统壁纸透传）及自定义微信启动动画。
- 防撤回消息升级为液态玻璃胶囊样式。
- 新增功能级「?」重点说明、风险提示标识，以及重启生效与即时生效区分提示。
- 新增启动使用授权与公告弹窗，内置一键复制官方 QQ 群号。
- 新增主微信（User 0）与多用户 / ColorOS 分身（User 999）独立识别、真实注入状态检测与独立开关。
- 合并「清除配置并重置适配」并增加一键重启微信；合并「版本与检查更新」并对接 GitHub Releases（`Escareal/Escareal-WeChat`）。
- 适配主流 Root 管理器安装脚本（Magisk / KernelSU / KernelSU Next / SukiSU / APatch）。

### 修复
- 修复通知栏快捷回复发送后持续转圈的问题。
- 修复朋友圈防撤回与朋友圈评论防撤回失效问题。
- 修复消息时间增强末尾多出 `|3` 的问题。
- 修复首页右上角 `+` 菜单入口图标渲染异常与设置页顶部视觉溢出问题。
- 修复模块自适应图标黑边问题。
- 解除 `staticScope` 固定作用域限制以支持多用户/分身作用域选择。

### 精简
- 移除 18 项低频或冗余旧功能，聚焦核心高频体验。

### 已知说明
- Android 15～17（含 16 KB 页）及部分 ROM/Root 组合仍在持续验证中，欢迎通过官方 QQ 群 `1127855728` 反馈设备环境与日志。
