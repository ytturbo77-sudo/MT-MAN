# Security Policy

## Core Security Guarantees

1. **No Arbitrary Shell Execution**: Shizuku integration uses a strict allowlist of read-only checks. User text is never passed to shell processes.
2. **No Anti-Cheat Tampering**: MT MAN never reads third-party game memory, injects inputs, modifies game files, or bypasses OS protections.
3. **Least-Privilege Permissions**: No `ROOT`, Accessibility Service, `QUERY_ALL_PACKAGES`, or broad storage permissions are requested.
4. **Local-Only Data**: Diagnostic records remain on-device in Room Database and DataStore Preferences. Exports occur only through user-initiated `FileProvider` sharing.
5. **Input & Export Hardening**: Custom network hosts are validated via strict regex allowlist. CSV exports neutralize spreadsheet formula injection (`=`, `+`, `-`, `@`).
6. **Network Security**: Cleartext HTTP traffic is disabled (`android:usesCleartextTraffic="false"`). Speed tests use bounded HTTPS transfers.
7. **Audit Logging**: Sensitive lifecycle events (Shizuku binder/permissions, allowlist checks, session start/stop, speed tests, optimization snapshots) are logged locally inside `audit_logs`.

## Reporting a Vulnerability

Please open a private security advisory in the repository rather than posting exploit details publicly.
