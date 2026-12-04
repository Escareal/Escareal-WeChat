# Security Policy — Escareal WeChat

## Supported Versions

| Version | Supported | Notes |
| --- | --- | --- |
| `1.1.x` | Yes | Current formal signed Release line (`v1.1.0+`) |
| `< 1.1.0` | No | Legacy/debug pre-release builds; please upgrade |

## Security Architecture & Privacy Guarantees

1. **Zero Telemetry / Zero Author Servers**: Escareal WeChat does not collect analytics, crash telemetry, device fingerprints, chat logs, contacts, or WeChat credentials.
2. **Explicit Opt-In Network Access**:
   - The app holds only `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE`.
   - Network requests occur **only** when the user explicitly taps **"检查更新"** (Check for Updates) or confirms an in-app update download.
   - Update checks target `https://github.com/Escareal/Escareal-WeChat` directly first (HTTPS-only), with verified HTTPS mirrors used strictly as fallback and verified against SHA-256 + signing certificate fingerprint (`UpdateManifest.kt`).
3. **Default-Deny WeChat Database Access Gate (`WeChatDatabaseGate`)**:
   - All direct SQLite read/write/transaction helpers (`WeDatabaseApi`) and SQLite wrapper hooks (`HideContactsSql`) enforce `WeChatDatabaseGate`.
   - Core message anti-recall hooks are explicitly scoped (`coreMessageRead = true`).
4. **Sanitized Logging (`WeLogger`)**:
   - Sensitive patterns (tokens, cookies, secrets, phone numbers, chat identifiers) are redacted before logging, and file logging is opt-in and restricted to app-private storage.
5. **Native Library & Injection Integrity**:
   - Native libraries (`libwekit_native.so`, `libwekite_zygisk.so`) contain zero networking crates and zero remote code loading.
   - Root module ZIP packages verify every extracted file against embedded `.sha256` sidecars during installation (`verify.sh`).
6. **Release Signing**:
   - Formal releases are signed with the project's 4096-bit RSA release certificate using APK Signature Scheme v2/v3/v4 (`enableV1Signing = false`). Debug-signed APKs are rejected by the release packager.

## Reporting a Vulnerability

Please **do not** open a public GitHub issue for security vulnerabilities.

1. Use **GitHub Private Security Advisories** at `https://github.com/Escareal/Escareal-WeChat/security/advisories/new`.
2. Include:
   - Affected version (`versionName` / `versionCode`) and Android / Root framework version
   - Exact file path, symbol, or reproduction steps
   - Impact assessment and suggested remediation (if known)
3. Response targets:
   - Initial acknowledgement: within **72 hours**
   - Triage & fix plan: within **7 days**
   - Coordinated disclosure after a signed patch release is published.
