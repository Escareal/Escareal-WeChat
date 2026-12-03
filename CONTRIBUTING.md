# 贡献指南

欢迎参与 **Escareal WeChat** 的交流、测试与代码贡献！

## 提交 Bug 与功能建议
请直接加入官方交流 QQ 群 **`1127855728`** 反馈，并尽量提供：
1. 设备型号、Android 版本与 ROM（如 ColorOS / HyperOS / 类原生）。
2. Root 方案与框架版本（如 Magisk / KernelSU Next / Vector 2.2 / LSPosed）。
3. 微信版本号与构建号（如 `8.0.80 (3220)`），以及是否为主微信或分身（User 999）。
4. 问题复现步骤与脱敏后的相关日志（**请勿发送个人微信号、聊天记录或数据库文件**）。

## 提交 Pull Request 规范
1. 基于 `main` 分支创建功能或修复分支，保持每次 PR 改动聚焦单一主题。
2. 遵循项目既有约定：
   - 新增功能使用 `@Feature` 注解并继承 `SwitchFeature` / `ClickableFeature` / `ApiFeature`。
   - 严禁在 `hookBefore` / `hookAfter` 外层无差别吞掉异常。
   - 不得引入遥测、闭源追踪库或未经说明的外网通信。
   - 请勿提交微信反编译源码、个人聊天数据库、私钥/签名文件或本机绝对路径脚本。
3. 提交前请确保本地 JVM 单元测试与 Debug 构建通过：
   ```bash
   ./gradlew :app:testStandardDebugUnitTest :app:assembleStandardDebug
   ```
4. 如涉及 Hook 行为，请在说明中如实标注已在哪些真机/微信版本上完成测试，未测试项请明确写明“未真机验证”。

## 开源协议
向本项目提交的贡献将默认以 **GNU GPL v3.0** 协议发布。
