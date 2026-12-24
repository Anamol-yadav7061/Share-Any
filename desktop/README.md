# SHARE ANY Desktop (Windows, macOS, Linux)

Dedicated native desktop shell powered by **Tauri v2 + Rust**, sharing the exact **SHARE ANY Protocol v1** (`/shared-protocol/PROTOCOL.md`) with the Android app and Browser Receiver.

## Build Native Installers

Prerequisites: Rust (`rustup`), Node.js, and platform prerequisites (`WebView2` on Windows, Xcode CLT on macOS, `webkit2gtk` on Linux).

```bash
# From /desktop
npx @tauri-apps/cli@2 build
```

Outputs:
- **Windows 10/11**: `.msi` and NSIS `.exe`
- **macOS (Apple Silicon & Intel)**: `.dmg` and `.app`
- **Linux**: `.AppImage` and `.deb`

> Note: Desktop binaries must be compiled on their target OS (or CI matrix). They are not compiled inside the Android-only build container.

## Keyboard Shortcuts Specification

| Shortcut | Action |
|---|---|
| `Ctrl / Cmd + 1` | Home / Dashboard |
| `Ctrl / Cmd + S` | Send Files |
| `Ctrl / Cmd + R` | Receive & Public Dropzone |
| `Ctrl / Cmd + H` | Activity & Advanced Search |
| `Ctrl / Cmd + I` | Shared Inbox |
| `Ctrl / Cmd + B` | Universal Clipboard |
| `Ctrl / Cmd + P` | Privacy, Pairing & Reports |
| `Ctrl / Cmd + ,` | Settings |
| `Ctrl / Cmd + K` | Quick QR Scanner |
| `Esc` | Go back / Close active overlay |

## Extended Local Endpoints (Protocol v1)

- `POST /pair` — Redeem single-use pairing code (requires explicit approval on host)
- `POST /remote` — Bearer-token authorized remote control (`stop`, `cancel`, `list`)
- `GET /drop/{dropToken}` & `POST /drop/{dropToken}/upload` — Isolated drop-only Public Dropzone routing to Shared Inbox
- `GET / POST /s/{token}/clipboard` — Bidirectional Universal LAN Clipboard sync

