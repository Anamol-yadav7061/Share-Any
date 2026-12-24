# Contributing to SHARE ANY

Thank you for helping improve **SHARE ANY**. Every change should preserve cross-platform compatibility under [`shared-protocol/PROTOCOL.md`](shared-protocol/PROTOCOL.md) and our neutral grey minimal UI design.

## Development Setup

- **Android (`/app`)**: Android Studio or CLI with JDK 17+.
  ```bash
  ./gradlew :app:testDebugUnitTest
  ./gradlew :app:assembleDebug
  ```
- **Web Receiver (`/web-receiver`)**: Node.js 18+.
  ```bash
  node --check web-receiver/server.js
  PORT=8080 node web-receiver/server.js
  ```
- **Desktop (`/desktop`)**: Rust stable, Node.js 20+, and OS Tauri v2 prerequisites.
  ```bash
  cd desktop && npx @tauri-apps/cli@2 build
  ```

## Commit Convention

Our automated release notes generator (`.github/scripts/generate-release-notes.mjs`) groups commits using Conventional Commits:

- `feat:` — New user-facing features
- `fix:` — Bug fixes
- `perf:` / `refactor:` / `style:` / `docs:` / `build:` — Improvements

## Design & Security Rules

1. Keep the neutral grey palette (Dark `#17191D/#202329/#272B31`, Light `#F1F2F4/#FFFFFF/#E1E3E7`). Do not introduce orange, saffron, pink, or neon effects.
2. Never hardcode API keys, signing keystores, or credentials.
3. Never add fabricated screenshots, fake release links, or mock transfer progress.
4. Keep changes covered by automated checks before tagging a release.

## Creating a Release

See [`.github/release-template.md`](.github/release-template.md). Only push semantic tags (`v1.0.0`, `v1.1.0-beta.1`) when checks are green.
