# Security Policy

## Reporting a Vulnerability

Please do **not** open a public issue for security vulnerabilities. Report suspected vulnerabilities privately by emailing **anamolsir7061@gmail.com** with reproduction details, affected platform, and version tag.

## Security Invariants

1. **HTTPS for Internet Transfers:** Public transfers must use TLS/HTTPS endpoints.
2. **No Automatic File Execution:** Downloaded files and exported APKs are sanitized (`[^a-zA-Z0-9._\-() ]` replaced) and never executed automatically.
3. **Token-Gated Offline Sessions:** Local HTTP sessions require a cryptographically random URL token and forbid directory listing.
4. **Streaming Integrity:** Files stream in fixed 64 KB buffers with `X-SHA256` digests and `StatFs` storage availability checks (`507 Insufficient Storage`).
5. **Rate Limiting & Expiry:** Per-IP sliding-window rate limits, optional passcode hashing, download limits, and background expiry cleanup protect both local and online servers.
6. **Secrets Hygiene:** No API keys, passwords, or release keystores are stored in git. Configure Android release signing via GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).
