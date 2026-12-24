<div align="center">

<img src="docs/assets/hero-banner.svg" alt="SHARE ANY — Universal Online and Offline File Sharing" width="100%" />

<br />

[![Latest Release](https://img.shields.io/github/v/release/Anamol-yadav7061/Share-Any?style=flat-square&color=373B43&labelColor=202329&label=latest%20release)](https://github.com/Anamol-yadav7061/Share-Any/releases/latest)
[![Version](https://img.shields.io/badge/version-1.0.0-A1A1AA?style=flat-square&labelColor=202329)](#platform-downloads)
[![License](https://img.shields.io/badge/license-MIT-F3F4F6?style=flat-square&labelColor=202329)](LICENSE)
[![Build Status](https://img.shields.io/github/actions/workflow/status/Anamol-yadav7061/Share-Any/release.yml?style=flat-square&labelColor=202329&label=release%20ci)](.github/workflows/release.yml)

<br />

![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024%2B)-272B31?style=flat-square&logo=android&logoColor=F3F4F6)
![Windows](https://img.shields.io/badge/Windows-10%20%2F%2011-272B31?style=flat-square&logo=windows&logoColor=F3F4F6)
![macOS](https://img.shields.io/badge/macOS-Apple%20Silicon%20%26%20Intel-272B31?style=flat-square&logo=apple&logoColor=F3F4F6)
![Linux](https://img.shields.io/badge/Linux-AppImage%20%26%20DEB-272B31?style=flat-square&logo=linux&logoColor=F3F4F6)
![Browser](https://img.shields.io/badge/Web%20Receiver-No%20Install-272B31?style=flat-square&logo=googlechrome&logoColor=F3F4F6)

<p align="center">
  <a href="#platform-downloads">Downloads</a> ·
  <a href="#features">Features</a> ·
  <a href="#animated-overview">Visuals</a> ·
  <a href="#getting-started">Getting Started</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#security">Security</a> ·
  <a href="#release-automation">Release CI</a>
</p>

</div>

---

## About SHARE ANY

**SHARE ANY** is a cross-platform, online and offline file-sharing ecosystem built around one rule: **the receiving device never needs the app installed.**

Whether you are moving files over Local Wi-Fi with zero internet, connecting over a mobile hotspot, exporting installed Android APKs (including Split-APK bundles), or streaming files over HTTPS via the companion Node.js relay, every client speaks the single **[Shared Transfer Protocol v1](shared-protocol/PROTOCOL.md)**.

---

## Features

| Capability | Description |
|---|---|
| **Offline File Sharing** | Embedded multi-threaded HTTP/1.1 server (`ServerSocket`) with 64 KB chunked streaming, HTTP `Range` (`206 Partial Content`) resume, and zero internet usage. |
| **Online File Sharing** | Streaming HTTPS upload/download engine (`OkHttp`) paired with the deployable zero-dependency Node.js relay (`web-receiver/server.js`). |
| **Zero-Install Browser Receiver** | Responsive standalone dark/light receiver page served directly at `/s/{token}` (offline) or `/d/{id}` (online) with drag-and-drop browser-to-host uploads. |
| **Cross-Platform Ecosystem** | Native Android app (Kotlin / Compose), Tauri v2 + Rust desktop shell for Windows, macOS, and Linux, plus any modern browser (Chrome, Safari, Edge, Firefox). |
| **QR Sharing & Scanner** | Instant QR code generation (ZXing) and in-app CameraX scanner for pairing without typing IP addresses. |
| **Device Discovery** | mDNS / DNS-SD (`_shareany._tcp.`) local network discovery and honest Android Wi-Fi Direct peer scanning. |
| **APK & Split-APK Export** | Inspects visible launcher apps (user/system filter) and exports untouched Base `.apk`, Split-APK `.zip`, or `.xapk` archives with original signatures preserved and SHA-256 verification. |
| **Smart Transfer Controls** | Configurable concurrent transfer queue, local bandwidth limiting, `StatFs` free-storage check (`507` guard), duplicate detection (name/size + SHA-256), Data Saver Mode, Guest Receive Mode, and auto-organized downloads. |
| **Transfer History & Clipboard** | Cloud-synced transfer history, analytics summary, and shared clipboard backed by Firebase Firestore behind Google Sign-In. |
| **Universal Android Share Sheet** | Accepts `ACTION_SEND` and `ACTION_SEND_MULTIPLE` directly from any app to queue files or shared text. |
| **Multilingual UI & Accessibility** | Minimal neutral grey Dark, Light, and System themes with English and Hindi (`values-hi`) localization and 48 dp touch targets. |
| **Shared Inbox & Dropzone** | Quarantine incoming files from unknown senders or drop-only `/drop/{dropToken}` links with Accept/Preview/Reject, size limits, and category filters. |
| **Pairing & Remote Control** | Single-use expiring pairing codes/QR with explicit approval and scoped remote transfer control (stop/cancel/list). |
| **Archives, Clipboard & Watch** | Bidirectional Universal LAN Clipboard, SAF Folder Watch (opt-in auto-queue), streaming ZIP bundling, and safe Zip-Slip-guarded extraction. |
| **Reports & Advanced Search** | Speed comparison across transports, daily/weekly offline vs online usage reports, multi-facet history search (name, peer, SHA-256, mode, date, size), and redacted diagnostic report export. |
| **Keyboard Shortcuts** | Hardware keyboard navigation on Android tablets/foldables/Chromebooks (`Ctrl/Cmd + 1/S/R/H/I/B/P/,/K`, `Esc`) aligned with the desktop app specification. |

---

## Animated Overview

### Offline & Online Transfer Modes

<p align="center">
  <img src="docs/assets/flow-offline-online.svg" alt="Offline vs Online Transfer Flow" width="100%" />
</p>

### Transfer & Verification Pipeline

<p align="center">
  <img src="docs/assets/transfer-pipeline.svg" alt="4-Stage Transfer and APK Export Pipeline" width="100%" />
</p>

### Neutral Grey Design System (Dark / Light / System)

<p align="center">
  <img src="docs/assets/theme-preview.svg" alt="Dark Mode and Light Mode neutral grey design tokens" width="100%" />
</p>

> **Real Device Screenshots & GIFs:** To keep this repository strictly honest, no fabricated screenshots are committed. Capture real recordings of Dashboard, Dark/Light Mode, Send/Receive, Device Discovery, QR pairing, and Cross-Platform transfers into [`docs/screenshots/`](docs/screenshots/README.md).

---

## Platform Downloads

<!-- RELEASE_SECTION_START -->
> **Release Artifacts:** Installers and APKs are built and attached automatically by [`.github/workflows/release.yml`](.github/workflows/release.yml) when a semantic version tag (e.g., `v1.0.0`) is pushed or the **Release** workflow is run manually. Once published, [`.github/workflows/update-readme.yml`](.github/workflows/update-readme.yml) replaces this table with direct release asset links and sizes.

| Platform | Package Formats | CI Workflow | Downloads |
|---|---|---|---|
| **Android 7.0+ (API 24+)** | `share-any-android-vX.Y.Z.apk` (or `-debug.apk` if keystore secrets are unset) | [`build-android.yml`](.github/workflows/build-android.yml) | [Releases](https://github.com/Anamol-yadav7061/Share-Any/releases) |
| **Windows 10 / 11** | `.msi` & NSIS `.exe` installer | [`build-windows.yml`](.github/workflows/build-windows.yml) | [Releases](https://github.com/Anamol-yadav7061/Share-Any/releases) |
| **macOS** | `.dmg` disk image | [`build-macos.yml`](.github/workflows/build-macos.yml) | [Releases](https://github.com/Anamol-yadav7061/Share-Any/releases) |
| **Linux** | `.AppImage` & `.deb` packages | [`build-linux.yml`](.github/workflows/build-linux.yml) | [Releases](https://github.com/Anamol-yadav7061/Share-Any/releases) |
| **Checksums** | `SHA256SUMS.txt` | [`release.yml`](.github/workflows/release.yml) | [Releases](https://github.com/Anamol-yadav7061/Share-Any/releases) |
<!-- RELEASE_SECTION_END -->

---

## Supported Platforms

| Sender → Receiver | Offline Local Wi-Fi | Mobile Hotspot | Wi-Fi Direct | Online HTTPS Link |
|---|---|---|---|---|
| Android → Android | Yes (HTTP + QR) | Yes | Android P2P | Yes (with relay URL) |
| Android → Windows / macOS / Linux | Yes (Browser / Desktop) | Yes | Not supported on macOS | Yes (with relay URL) |
| Android → iPhone / iPad | Yes (Safari Receiver) | Yes | Not supported | Yes (with relay URL) |
| Desktop ↔ Desktop | Yes (Tauri + HTTP) | Yes | Platform-dependent | Yes (with relay URL) |
| Browser → Android / Desktop | Yes (Drag-and-drop) | Yes | No | Yes (with relay URL) |

---

## Installation Guide

- **Android:** Download the `.apk` from the latest release, verify it against `SHA256SUMS.txt`, and install it. Allow installation from your browser/files app if prompted.
- **Windows 10/11:** Run the `.msi` or `.exe` installer (unsigned builds trigger a standard SmartScreen notice until code-signing secrets are configured).
- **macOS:** Open the `.dmg` and drag **SHARE ANY** into **Applications**.
- **Linux:** For `.AppImage`, run `chmod +x *.AppImage && ./*.AppImage`. For `.deb`, run `sudo dpkg -i *.deb`.
- **Browser Receivers:** No installation required — scan the sender's QR code or open the local/HTTPS URL.

---

## Getting Started (From Source)

### 1. Android App (`/app`)
```bash
# Requires JDK 21+ and Android SDK
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

### 2. Companion Online Web Receiver (`/web-receiver`)
```bash
# Zero external dependencies — Node.js 18+
PORT=8080 PUBLIC_BASE_URL=https://your-domain.example node web-receiver/server.js
```
Then paste your HTTPS URL into **SHARE ANY → Settings → Online Transfer Endpoint**.

### 3. Desktop Shell (`/desktop`)
```bash
# Requires Rust, Node.js 20+, and OS WebView dependencies
cd desktop
npx @tauri-apps/cli@2 build
```

---

## Architecture

<p align="center">
  <img src="docs/assets/architecture.svg" alt="SHARE ANY Architecture Diagram" width="100%" />
</p>

### Repository Structure
```text
.
├── app/                          # Native Android app (Kotlin, Jetpack Compose, Material 3)
├── desktop/src-tauri/            # Tauri v2 + Rust desktop client (Windows / macOS / Linux)
├── web-receiver/                 # Zero-dependency Node.js online relay & browser UI
├── shared-protocol/PROTOCOL.md   # Shared Transfer Protocol v1 specification
├── docs/assets/                  # Lightweight animated SVGs & diagrams
├── docs/screenshots/             # Place real device screenshots & GIFs here
├── .github/workflows/            # CI/CD workflows (build, release, README sync)
├── .github/scripts/              # Release notes & README sync Node.js scripts
├── firestore.rules               # Zero-trust Firestore security rules
├── firebase-blueprint.json       # Firestore data model blueprint
├── CONTRIBUTING.md               # Contribution & commit guidelines
├── SECURITY.md                   # Security invariants & vulnerability reporting
└── CHANGELOG.md                  # Release history
```

---

## Technology Stack

- **Android:** Kotlin, Jetpack Compose, Material 3, Navigation/BackHandler, Coroutines & Flow, DataStore, CameraX, ZXing, OkHttp, Coil
- **Cloud Sync (Optional):** Firebase Auth (Google Sign-In via Credential Manager), Cloud Firestore, and Firebase App Check. Core Guest Mode transfers require zero account.
- **Desktop:** Tauri v2, Rust, Tokio, SHA-2
- **Web Receiver & Automation:** Node.js (zero external dependencies)
- **CI/CD:** GitHub Actions (`ubuntu-latest`, `windows-latest`, `macos-latest`, `ubuntu-22.04`)

---

## Security

- **Token-Gated Sessions:** Offline transfers use random URL tokens (`>= 20` chars) with zero directory listing.
- **No Auto-Execution:** Received files (including APKs) are sanitized and never executed automatically.
- **Integrity Verification:** Fixed 64 KB streaming buffers compute and expose `X-SHA256` digests.
- **Protection Controls:** Optional passcode (`SHA-256` hash check), expiry timer, download count limit, sliding-window per-IP rate limiting, and `StatFs` free-storage checks.
- **No Hardcoded Secrets:** Release signing uses GitHub Actions Secrets (`ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`).

See [SECURITY.md](SECURITY.md) for responsible disclosure instructions.

---

## Release Automation

GitHub Actions workflows in `.github/workflows/` manage builds and stable releases:

| Workflow | Purpose |
|---|---|
| `build-android.yml` | Runs `:app:testDebugUnitTest`, builds signed release APK (or labeled `-debug.apk` fallback), outputs SHA-256 checksum. |
| `build-windows.yml` | Builds Tauri v2 `.msi` & NSIS `.exe` installers on `windows-latest`. |
| `build-macos.yml` | Builds Tauri v2 `.dmg` bundle on `macos-latest`. |
| `build-linux.yml` | Builds Tauri v2 `.AppImage` & `.deb` packages on `ubuntu-22.04`. |
| `release.yml` | Orchestrates validation + all 4 platform builds on `vX.Y.Z` tags; refuses to publish if any check or build fails; marks stable tags as **Latest** and keeps `-alpha`/`-beta`/`-rc` tags as **Pre-release**. |
| `update-readme.yml` | Syncs the `RELEASE_SECTION` download table in `README.md` with the real latest stable GitHub Release assets. |

### Publishing a Version
```bash
git tag -a v1.0.0 -m "SHARE ANY v1.0.0"
git push origin v1.0.0
```
To configure signed Android release APKs, add `ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` under **Repository Settings → Secrets and variables → Actions**.

---

## Troubleshooting

- **Receiver browser cannot open the local URL:** Confirm both devices are on the same Wi-Fi network without client/AP isolation, or enable Mobile Hotspot on the sender.
- **Wi-Fi Direct shows no peers on iPhone/Mac:** Expected OS limitation — use Local Wi-Fi or Hotspot with the QR code instead.
- **Online upload asks for an endpoint:** Deploy `web-receiver/server.js` behind HTTPS and save its URL in **Settings → Online Transfer Endpoint**.
- **Split-APK app disables Standard APK export:** Required so ABI, language, and density splits remain intact; export as `.xapk` or Split-APK `.zip`.

---

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request and use the issue/PR templates in `.github/`.

---

## License

Released under the [MIT License](LICENSE).

---

## Contact

- **Maintainer:** SHARE ANY Team
- **Email:** [anamolsir7061@gmail.com](mailto:anamolsir7061@gmail.com)
- **Issues & Feature Requests:** [GitHub Issues](https://github.com/Anamol-yadav7061/Share-Any/issues)
