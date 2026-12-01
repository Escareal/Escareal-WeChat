# Escareal WeChat 版本与构建

本分支是 `WeKite-Private` 的隔离构建副本，面向 `dev.escareal.wechat`，不继承上游的公开发布和自动更新流程。

## 版本字段

- `versionCode`：`app/build.gradle.kts` 的 `defaultConfig.versionCode`
- `versionName`：`app/build.gradle.kts` 的 `defaultConfig.versionName`
- Git 提交：构建时通过 `git rev-parse --short=7 HEAD` 注入 `BuildConfig.COMMIT_HASH`
- 构建时间：编译时注入 `BuildConfig.BUILD_TIMESTAMP`

发布前必须递增 `versionCode`。升级安装必须继续使用同一签名密钥，否则 Android 会拒绝覆盖安装。

## 构建方式

项目唯一构建编排入口是 `cargo xtask`（仓库根部的 `x` 是它的包装）：

```powershell
pwsh -File scripts/build-private-windows.ps1 -Command build
pwsh -File scripts/build-private-windows.ps1 -Command zygisk
```

该脚本只在当前进程设置 D 盘工具路径和离线缓存，不修改系统环境变量、注册表或服务。它执行：

1. 校验 NDK 的 `source.properties`，不伪造版本；
2. 编译 ARM64/ARMv7 原生库并刷新 `app/src/main/jniLibs/`；
3. 通过 Gradle `assembleStandardRelease` 生成 APK；
4. 通过 xtask 打包 Zygisk 模块 ZIP。

不使用已经存在的旧 `.so` 或旧 APK 冒充本次构建产物。没有连接手机时，构建成功不等于微信注入、支付流程或 Android 17 兼容性已经通过。

## 签名

- 发布必须使用用户私有 keystore，不得提交到仓库。
- 当前交付的 test-signed APK 使用本机已有 Android debug keystore，仅用于安装测试，不应作为长期发布签名。
- 正式签名可通过 `ESCAREAL_WECHAT_KEYSTORE_FILE`、`ESCAREAL_WECHAT_KEYSTORE_PASSWORD`、`ESCAREAL_WECHAT_KEY_ALIAS`、`ESCAREAL_WECHAT_KEY_PASSWORD` 提供；密码不得写入源码或日志。

## 发布产物

- APK：`app/build/outputs/apk/standard/release/`
- Zygisk ZIP：`wekite-zygisk/release/`
- 本机交付目录：`D:\WeKite-Build-Sandbox\dist\`

不提供原作者更新接口、公开 CI 自动发布或远程 `update.json`。每次交付应附上 SHA-256 和实际构建日志。
