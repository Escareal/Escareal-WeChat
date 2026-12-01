# Escareal WeChat 1.0.0 Device Acceptance Checklist

Status: pending. No device was connected during this build.

## Environment

- Realme Neo7 (RMX5060)
- Android 17 / ColorOS 17
- KernelSU Next 3.4.2
- Vector 2.2
- Zygisk Next 1.5.3
- WeChat main app and ColorOS system clone

## Installation

- [ ] Back up module configuration and WeChat data independently.
- [ ] Confirm installed APK certificate; formal JKS differs from debug test builds.
- [ ] Uninstall incompatible debug package only after explicit approval.
- [ ] Install signed APK.
- [ ] Confirm version `1.0.0 (5)`.

## Injection and menu

- [ ] Vector lists the module and scope includes `com.tencent.mm`.
- [ ] Escareal entry appears in WeChat “+” menu.
- [ ] WeChat native menu items remain functional.
- [ ] Entry opens the Escareal settings page.
- [ ] Back, scroll, dialogs and status feedback work.

## Anti-recall and cache

- [ ] Core message-read permission ON.
- [ ] Incoming text/image/voice/video/file recall is handled.
- [ ] Outgoing recall behavior matches configuration.
- [ ] Group-admin recall behavior is checked.
- [ ] Media cache remains available after recall.
- [ ] Turning core read OFF blocks related behavior and reports it.

## Per-user isolation

- [ ] Main WeChat and system clone are both listed.
- [ ] Each can be selected independently.
- [ ] Settings do not overwrite each other.
- [ ] Restart preserves selection.
- [ ] WeChat upgrade preserves selection.

## Media vault

- [ ] Biometric/device-credential prompt is shown.
- [ ] Import creates encrypted local file.
- [ ] Export restores a readable file.
- [ ] Recycle bin, restore and permanent delete work.
- [ ] Corrupt file is rejected.
- [ ] Import/export failure does not delete source data.

## Update system

- [ ] Stable/Beta selection.
- [ ] GitHub Release check.
- [ ] Download pause/resume.
- [ ] SHA-256 mismatch is rejected.
- [ ] Wrong signer certificate is rejected.
- [ ] User confirmation opens system installer.
- [ ] PAT is not embedded in APK.

## Stability

- [ ] Cold start, WeChat restart and phone reboot.
- [ ] No crash loop; recovery path documented.
- [ ] Power/thermal/memory observations.
- [ ] 120 Hz scrolling and animation smoothness.

## Sign-off

Only checked items may be reported as verified. All unchecked items remain
pending.
