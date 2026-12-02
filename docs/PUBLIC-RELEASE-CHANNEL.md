# Escareal WeChat 公开发行渠道

源码开发仓库继续保持私有。应用只读取另一个公开发行仓库的 GitHub Releases。无需在应用或构建机中提供 GitHub 访问令牌。

## 构建时配置

- Gradle 属性 `escarealPublicReleaseRepository` 或环境变量 `ESCAREAL_PUBLIC_RELEASE_REPOSITORY` 接收 `owner/repo`。
- 从目标发行仓库的匿名 Releases API 核实可访问性后再绑定。留空时，更新页保持本地可用并报告未绑定公开渠道。
- 已知的私有源码仓库 `Escareal/-Escareal-WeChat` 不允许用作发行渠道。

## 发行附件

每个拟发布的版本都需要从签名后的实际 APK 生成 `update-manifest.json`。清单中的标签、渠道、APK 文件名、版本、SHA-256 以及签名证书必须与实际附件一致。仅当版本号高于设备上的版本时才会提供升级。稳定版使用 Stable，测试版使用 Beta 和 GitHub prerelease。

公开发布 APK 之前，还需按仓库 `LICENSE` 第 6 节为该产物提供对应源码，例如同一发行位置提供该版本对应源码归档。私有开发仓库及其提交历史可以保持私有。保留许可证及必要声明，归档不包含签名私钥、凭证或其他私人资料。

## 本轮验证

- 新增 JVM 测试，检查更新附件必须属于绑定的仓库和同一标签。跨仓库、标签不一致、附加查询参数、片段或路径上级跳转都会被拒绝。
- 尚无用户确认的公开发行仓库。没有发布 Release，也没有改变任何仓库的可见性。
