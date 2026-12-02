# 本轮交付 — 2026-12-02

功能提交：150169a646b1ed35d2d5f4b41295f9002562a8ca，分支 codex/final-acceptance。

## 产物
- APK：D:\WeKite-Build-Sandbox\dist\native-final-150169a6-signed\Escareal-WeChat-1.0.0-arm64-v8a-candidate.apk
- dev.escareal.wechat；1.0.0 / versionCode 6；仅 ARM64；无 MAIN/LAUNCHER / activity-alias；保留注入必要组件。
- SHA-256：`4ec6e3184daf4a67538ba203201bfec866a2a8f1c49e481ef681b84e74860c8b`
- apksigner verify --verbose --print-certs：Verifies；V3 true；唯一签名者。
- APK 和现有 JKS 别名 escareal-wechat 的公共证书 SHA-256：`779db8d6c3c2702dac304c030fc14487c38460a5440449c7d705a5c3be67dd9a`。
- 原有 ZIP 条目与签名前完全一致，仅增加 ESCAREAL.RSA、ESCAREAL.SF、MANIFEST.MF 签名元数据；16KB zipalign 通过。没有重新构建。
- verify 报告 V1/V2/V4 false、V3 true。V3 支持 Android 15～17；实际设备安装未测试。

## 本地验证
- 实际 APK 包含新原生 UI、账号卡片及实例开关；资源表含新冰蓝图标 res/T7.xml；不含已取消功能入口文字和 WebUI。
- JVM 单元测试 20 项，0 失败、0 错误；离线 xtask 刷新 native 后 Release 成功。
- 生成的实例脚本和 action.sh 仅 bash -n 语法检查通过，没有执行设备命令。
- 交付目录附修改清单、测试 XML、构建及签名记录、源码 ZIP 和逐文件 SHA-256 清单。源码 ZIP 包括两个子模块当前源码，不包含 JKS/密码或缓存。bsh 原有 build.gradle.kts 改动完整保留并标记。

## 未验证及限制
详见 NATIVE-UI-FINAL-2026-12-02.md。ColorOS 分身注入、Vector 用户作用域、KernelSU su 降 UID、跨用户助手可用性、账号/头像、实际折射观感、微信核心功能回归、功耗、运行时网络与卸载均待真机验收。缺少可核实的作者和 QQ 群，不编造信息。

该包仅认定为正式密钥签署的候选包，不是已通过真机完整验收的正式版。后续文档提交不改变已签署产物；BuildConfig.COMMIT_HASH 对应功能提交 150169a。
