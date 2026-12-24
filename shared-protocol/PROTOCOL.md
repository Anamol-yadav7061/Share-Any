# SHARE ANY — Shared Transfer Protocol v1

All SHARE ANY clients (**Android**, **Windows 10/11**, **macOS**, **Linux**, and **Web Browsers**) implement this single wire protocol so every platform can communicate seamlessly with or without an installed receiver app.

## 1. Local Discovery (Offline — No Internet Required)

- Service Type: `_shareany._tcp.` (mDNS / DNS-SD / Bonjour)
- Default Port Range: `8787`, `8788`, `8888`, or ephemeral OS port
- Health / Identity Probe:
  `GET /ping` → `200 OK`
  ```json
  { "app": "SHARE ANY", "device": "Pixel-9", "files": 2 }
  ```

## 2. Offline Local Session Endpoints (Token-Gated)

Every session uses a cryptographically random URL token (`token >= 20 chars`). No directory listing is permitted anywhere.

- `GET /s/{token}` — Responsive standalone HTML/CSS/JS Web Receiver (Dark `#17191D` / Light `#F1F2F4`).
- `GET /s/{token}/manifest.json` — JSON manifest containing `device`, `files[]` (`id`, `name`, `size`, `mime`, `sha256`), `clipboard`, and `expiresAt`.
- `GET /s/{token}/file/{fileId}` — 64 KB chunked streaming download with:
  - `Accept-Ranges: bytes`
  - `Range: bytes=start-end` → `206 Partial Content` (pause/resume)
  - `X-SHA256: <hex>` integrity header
- `POST /s/{token}/upload?name={encodedFileName}` — Streaming browser-to-host upload saving safely to `Downloads/ShareAny/` without auto-execution.

Optional passcode protection verifies `SHA-256(passcode)` via `?p=...` query parameter or `sa_pass` cookie (`SameSite=Lax`).

## 3. Online Relay Endpoints (HTTPS Required)

- `POST /api/upload?name={name}&expiryMinutes={min}&downloadLimit={limit}`
  - Headers: `X-File-Name`, `X-SHA256`, optional `X-Passcode-Hash`
  - Streams request body directly to object/disk storage (never loads entire file into RAM)
  - Returns `{ id, downloadUrl, size, sha256 }`
- `GET /d/{id}` — Browser receiver page (no app installation required)
- `GET /d/{id}/file` — Resumable `206 Partial Content` streaming download with `X-SHA256`

## 4. Security Invariants

1. Public internet transfers MUST use HTTPS.
2. Received files are NEVER executed automatically on any OS.
3. All filenames are sanitized before touching disk (`[^a-zA-Z0-9._\-() ]` replaced).
4. Sliding-window per-IP rate limiting protects local and online endpoints.
5. Files expire automatically and are removed by background cleanup.
6. SHA-256 digests are computed and verified via fixed 64 KB streaming buffers.

## 5. Compatibility Matrix

| Sender → Receiver | Offline Local Wi-Fi | Hotspot | Wi-Fi Direct | Online HTTPS Link |
|---|---|---|---|---|
| Android → Android | Yes (HTTP + QR) | Yes | Android P2P | Yes (with relay URL) |
| Android → Windows/Mac/Linux | Yes (Browser/Desktop) | Yes | Not supported on Mac/iOS | Yes (with relay URL) |
| Android → iPhone/iPad | Yes (Safari Receiver) | Yes | Not supported | Yes (with relay URL) |
| Desktop ↔ Desktop | Yes (Tauri + HTTP) | Yes | Platform-dependent | Yes (with relay URL) |
| Browser → Android/Desktop | Yes (Drag-and-drop upload) | Yes | No | Yes (with relay URL) |
