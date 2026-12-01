# Changelog

## 1.0.0 — 2026-12-01

### Added

- In-WeChat Escareal entry in the WeChat “+” menu.
- Core message-read permission, separate from broad database access.
- Per-user WeChat target discovery through `/data/user/<id>` and
  `/data/user_de/<id>` in addition to Android user services.
- GitHub Releases update client foundation:
  - Stable/Beta channel selection
  - manifest parsing
  - resumable download
  - SHA-256 and signer-certificate verification
  - system installer handoff
- App-private encrypted media vault:
  - explicit user import
  - AES-256-GCM encryption
  - biometric/device-credential gate
  - export, recycle bin, restore, permanent delete
- Runtime status card in module settings.
- Glass settings cards across the main settings sections.
- Voice speed dialog (0.5x–2x), seek and audio-focus handling as an explicit
  long-press voice action.

### Changed

- Database-backed anti-recall, media cache and join-group auto-DND use the
  core-message-read permission instead of the broad database permission.
- Version is `1.0.0` (`versionCode` 5).

### Removed

- Red-packet detail enhancement.
- Pay message bean.
- Group member operation monitor.
- Automatic speech-to-text.
- Automatic original-media viewing.
- New encrypted configuration backup module.

### Known limitations

- Full Liquid Glass settings experience is not complete.
- Voice playback speed, seeking and continuous playback are not implemented.
- GitHub Release live integration is not configured; no public release
  repository has been created.
- Media vault and per-user behavior are not device-verified.
- ColorOS clone handling and WeChat hook behavior require real-device testing.
- Real-time update push is not implemented; checks are manual/periodic only.
