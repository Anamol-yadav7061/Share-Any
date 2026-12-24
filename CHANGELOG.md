# Changelog

All notable changes to **SHARE ANY** are documented in this file.
Format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added
- GitHub Actions CI/CD workflows for Android (`build-android.yml`), Windows (`build-windows.yml`), macOS (`build-macos.yml`), Linux (`build-linux.yml`), release publishing (`release.yml`), and README download syncing (`update-readme.yml`).
- Zero-dependency release notes generator and README sync scripts (`.github/scripts/`).
- Animated dark-friendly SVG documentation assets (`docs/assets/`).
- Issue templates, PR template, release template, `CONTRIBUTING.md`, `SECURITY.md`, and `LICENSE`.

## [1.0.0] - 2026-12-24

### Added
- Native Android app (Kotlin, Jetpack Compose, Material 3) with neutral grey Dark / Light / System themes.
- Offline HTTP/1.1 streaming server with `Range` (`206`) resume, mDNS (`_shareany._tcp.`), Wi-Fi Direct helper, QR pairing/scanning, and browser-to-Android drag-and-drop uploads.
- Online HTTPS streaming engine (`OkHttp`) and companion zero-dependency Node.js Web Receiver (`web-receiver/server.js`).
- Tauri v2 + Rust desktop scaffold (`desktop/src-tauri/`) and Shared Transfer Protocol v1 (`shared-protocol/PROTOCOL.md`).
- Installed App Sharing & APK / Split-APK / XAPK export preserving original signatures untouched.
- Smart Transfer Queue concurrency limit, bandwidth throttling, `StatFs` storage guard, duplicate detection, Network Intelligence, Trusted Devices, Privacy & Permission Center, Transfer Analytics, Guest Receive Mode, auto-organized downloads, Universal Android Share Sheet, and Hindi/English localization.
- Firebase Google Sign-In, Firestore history/clipboard sync, App Check, and Firebase AI Logic tools.
