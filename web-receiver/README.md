# SHARE ANY — Deployable Online Web Receiver

This companion Node.js server provides internet-wide temporary file transfers for the **SHARE ANY** Android app. Receivers never need to install the app.

## Run Locally or on Any HTTPS Host (Cloud Run, Railway, Fly.io, VPS)

```bash
PORT=8080 PUBLIC_BASE_URL=https://your-domain.example node server.js
```

## Connect the Android App

1. Open **SHARE ANY → Settings → Online Transfer Endpoint**.
2. Paste your HTTPS receiver URL (`https://your-domain.example`).
3. Switch to **Send → Online Link** to stream files with expiry, download limits, optional passcode protection, and SHA-256 verification.

## Security Features

- Cryptographically random transfer IDs
- Streaming disk storage (no large files in RAM or database)
- Per-IP sliding-window rate limiting
- Automatic expiration cleanup every 60 seconds
- Optional passcode hash verification
- SHA-256 integrity header (`X-SHA256`)
- No public directory listing
