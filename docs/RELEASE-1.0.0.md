# Escareal WeChat 1.0.0 Release Notes

## Artifact

- File: `Escareal-WeChat-1.0.0-arm64-v8a-final.apk`
- Size: 14,301,751 bytes
- SHA-256: `9bb8cee4102e0047510dd101524bdb581a2fd9c9d2ef45c0576cb7a5aeab57ed`
- Package: `dev.escareal.wechat`
- Version: `1.0.0` (`versionCode` 5)
- minSdk: 28
- targetSdk: 37
- ABI: `arm64-v8a` (`armeabi-v7a` is not shipped because MMKV 2.4.2 has no 32-bit library)

## Signing

- JKS: `D:\WeKite-Build-Sandbox\signing\escareal-wechat-release.jks`
- Alias: `escareal-wechat`
- Certificate SHA-256:
  `779db8d6c3c2702dac304c030fc14487c38460a5440449c7d705a5c3be67dd9a`
- Certificate: `CN=Escareal WeChat Release`, RSA 2048
- `apksigner verify`: passed
- Verified schemes: v3
- v1/v2/v4: not present
- JKS and backup SHA-256:
  `34ff82e0b836876c16c1861906a7e8ab90b86409f51be92f057347eaee6a2d8c`

## Verified locally

- Kotlin/Java compile
- JVM unit tests
- Rust/Zygisk native build
- Release packaging
- Manifest/package/version/ABI
- APK signature and certificate fingerprint
- Update manifest generation with SHA-256 and signer pinning
- JKS/backup consistency

## Included in 1.0.0

- In-WeChat Escareal “+” menu entry
- Core message-read permission and database gate split
- Anti-recall, media cache and join-group auto-DND core-read authorization
- Per-user WeChat target discovery
- Encrypted media vault with biometric gate, import/export, ZIP export and recycle bin
- Stable/Beta update client foundation with download validation and system installer
- Liquid Glass settings cards and runtime status card

## Pending device verification

- “+” menu injection on real WeChat
- Anti-recall and media-cache behavior
- ColorOS clone detection and per-user isolation
- Voice speed dialog and audio-focus behavior
- Media vault biometric/import/export
- Update download and system installer
- Restart persistence, power, thermal and crash behavior
- Upgrade from an older installed package

## Known limitations

- Full Liquid Glass category/detail experience is not complete.
- Voice speed is exposed as an explicit long-press action, not a replacement for the native voice player.
- No real GitHub Release exists yet; live update checks are not verified.
- No real-time update push. GitHub Releases is polled manually/periodically only.
- Backup/restore module is intentionally not present.
- 32-bit ABI packaging must be checked on a device; ARM64 is the primary target.

## Secrets

No JKS, password, token, private WeChat database or user chat data is included
in this release document or the APK.
