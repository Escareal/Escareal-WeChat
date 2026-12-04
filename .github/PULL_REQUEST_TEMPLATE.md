## Summary

- What bug does this PR fix or what enhancement does it add?
- Related Issue: `#`

## Checklist (Required Before Merge)

- [ ] Changes are scoped to the stated issue (no unrelated UI or architecture rewrites)
- [ ] Native library hiding & module loading mechanisms (`wekite-zygisk/native/`, `app/src/main/jniLibs/`, `StartupAgent.kt`) are untouched (or changes explicitly approved)
- [ ] No new unrequested permissions, external network endpoints, or hardcoded IPs/credentials
- [ ] Any SQLite access enforces `WeChatDatabaseGate` and uses parameterized queries
- [ ] `:app:testStandardDebugUnitTest` passes
- [ ] `scripts/security-check.ps1` passes (ELF 16KB alignment, manifest, URL/IP scan)

## Verification Matrix (Be Honest — Never Fabricate)

| Check | Status (`Passed` / `Not Tested` / `N/A`) | Environment / Evidence |
| --- | --- | --- |
| JVM Unit Tests | | |
| Static Security & ELF 16KB Check | | |
| Android VM / Device APK Install | | |
| Root ZIP Install / Upgrade / Uninstall | | |
| Real WeChat Logged-in Hook Test | | |
