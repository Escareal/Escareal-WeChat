# 当前进度 — 2026-12-03

分支 `codex/final-acceptance`。在原基线提交 `e639f4f0` / `150169a6` 基础上已完成以下增量开发与本地验证：

1. **两阶段原生 Liquid Glass UI 优化**（提交 `36027e97`）：
   - 液态玻璃交互修复（静态容器卡滚动不触发按压缩放，可点击卡采用零回弹弹簧与 `LinearOutSlowInEasing` 触摸高光）、API 31/33 模糊与折射分档、系统省电广播兼容（API 28–32 / 33+）及系统“减弱动态效果”适配。
   - 动态导航栏安全区、大字号/窄屏单列自适应、「已启用功能」快捷入口与分类启用计数、同页实例开关实时联动（账号胶囊/实例卡/功能横幅）、恢复「好友管理」导航入口、首次欢迎弹窗 `WePrefs` 持久化与可滚动大字号排布、破坏性确认弹窗警示层级、搜索空态一键清除、表单内联校验与 TalkBack 无障碍语义。
   - 经本机 Codex CLI（`gpt-6.1-sol` / `medium`）多轮只读审查通过。
2. **群聊关键词与消息防撤回增强**（提交 `a47f3a8c` 及本轮闭环修订）：
   - 群聊关键词新增不可变运行快照防竞态、定时免打扰时段、可选引用回复正文匹配（禁用 DTD/外部实体 + `EntityResolver` 安全 DOM 解析顶层 `msg`/`appmsg`）、排除词与例外发件人过滤、按群唯一通知 `PendingIntent`。
   - 消息防撤回新增 `${sender}` 与紧接中文占位符支持、实时效果预览与恢复默认按钮，以及 `RecallDeduplicator` 同键互斥状态机（兼顾并发保留原消息与写入失败不拦截边界）。
3. **本机环境与官方全量编译测试**：
   - 已在本机 `C:\Android\Sdk` 补齐 `platforms;android-37.0` 与 `build-tools;37.0.0`。
   - 官方离线 `:app:testStandardDebugUnitTest` **38/38 全部通过**（0 失败、0 错误），`:app:assembleStandardDebug` 完整编译打包绿灯（`app/build/outputs/apk/standard/debug/WeKite-1.0.0-standard-debug.apk`）。

## 剩余待办（需在构建机 / 真机完成）
- 正式签名 Release APK / Zygisk 打包：仍需在具备 NDK r30 Beta 1 + Rust Android targets + 既有 JKS 密钥的环境中通过 `scripts/build-private-windows.ps1` 刷新 native 库并签名。
- 真机专项验收：ColorOS 主微信与分身注入、AGSL 折射实机观感、防撤回/群聊关键词/账号头像及微信原生核心功能回归（由用户自行连接真机测试）。
- 保留原有脏 `libs/common/bsh` 子模块与既有未跟踪审计文件；没有 push 或绑定公开更新源。
