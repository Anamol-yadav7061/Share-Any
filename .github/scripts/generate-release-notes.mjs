#!/usr/bin/env node
// Generates structured, honest release notes from real git commits and staged build artifacts.
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";

function parseArgs(argv) {
  const args = {};
  for (let i = 2; i < argv.length; i += 2) {
    args[argv[i].replace(/^--/, "")] = argv[i + 1] ?? "";
  }
  return args;
}

function getPreviousTag(currentTag) {
  try {
    const out = execFileSync("git", ["tag", "--sort=-v:refname"], { encoding: "utf8" });
    const tags = out
      .split(/\r?\n/)
      .map((t) => t.trim())
      .filter((t) => /^v\d+\.\d+\.\d+/.test(t) && t !== currentTag);
    return tags[0] || "";
  } catch {
    return "";
  }
}

function getCommits(prevTag) {
  const range = prevTag ? `${prevTag}..HEAD` : "HEAD";
  try {
    const raw = execFileSync("git", ["log", range, "--pretty=format:%s (%h)"], {
      encoding: "utf8",
      maxBuffer: 1024 * 1024,
    });
    return raw.split(/\r?\n/).map((l) => l.trim()).filter(Boolean).slice(0, 60);
  } catch {
    return [];
  }
}

function categorize(commits) {
  const features = [];
  const improvements = [];
  const fixes = [];
  const other = [];

  for (const line of commits) {
    const low = line.toLowerCase();
    if (/^feat(\(.+\))?!?:/.test(low)) features.push(line.replace(/^feat(\([^)]+\))?!?:\s*/i, ""));
    else if (/^fix(\(.+\))?!?:/.test(low)) fixes.push(line.replace(/^fix(\([^)]+\))?!?:\s*/i, ""));
    else if (/^(perf|refactor|style|ui|docs|build)(\(.+\))?!?:/.test(low)) {
      improvements.push(line.replace(/^(perf|refactor|style|ui|docs|build)(\([^)]+\))?!?:\s*/i, ""));
    } else if (!/^chore(\(.+\))?:\s*bump/i.test(low)) {
      other.push(line);
    }
  }
  return { features, improvements, fixes, other };
}

function formatSize(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function classifyPlatform(name) {
  const low = name.toLowerCase();
  if (low.endsWith(".apk")) return "Android";
  if (low.endsWith(".msi") || low.endsWith(".exe")) return "Windows 10/11";
  if (low.endsWith(".dmg")) return "macOS";
  if (low.endsWith(".appimage") || low.endsWith(".deb")) return "Linux";
  if (low.includes("sha256")) return "Checksums";
  return "Other";
}

const args = parseArgs(process.argv);
const tag = args.tag || "v1.0.0";
const isRolling = tag === "latest";
const repo = args.repo || "";
const distDir = args.dist || "dist";
const isPrerelease = args.prerelease === "true";
const outFile = args.out || "release-notes.md";

const prevTag = getPreviousTag(tag);
const commits = getCommits(prevTag);
const { features, improvements, fixes, other } = categorize(commits);

let assets = [];
if (fs.existsSync(distDir)) {
  assets = fs
    .readdirSync(distDir)
    .filter((f) => fs.statSync(path.join(distDir, f)).isFile())
    .sort()
    .map((f) => ({
      name: f,
      platform: classifyPlatform(f),
      size: formatSize(fs.statSync(path.join(distDir, f)).size),
      url: repo
        ? `https://github.com/${repo}/releases/download/${encodeURIComponent(tag)}/${encodeURIComponent(f)}`
        : f,
    }));
}

const bullet = (items, fallback) =>
  items.length > 0 ? items.map((i) => `- ${i}`).join("\n") : `- ${fallback}`;

const downloadRows =
  assets.length > 0
    ? assets.map((a) => `| ${a.platform} | [\`${a.name}\`](${a.url}) | ${a.size} |`).join("\n")
    : "| — | No staged artifacts found in build directory | — |";

const compareLine =
  prevTag && repo
    ? `\n**Full Changelog**: https://github.com/${repo}/compare/${prevTag}...${tag}\n`
    : "";

const rollingSha = process.env.GITHUB_SHA ? process.env.GITHUB_SHA.slice(0,7) : "local";
const markdown = `# SHARE ANY ${isRolling ? "Latest (Auto Build)" : tag}${isPrerelease ? " (Pre-release)" : ""}

## What's New
${
  isRolling
    ? `Rolling latest build of **SHARE ANY** — automatically built from the newest changes on \`main\` (commit \`${rollingSha}\`). This release is updated automatically whenever new changes are pushed.`
    : isPrerelease
    ? `This pre-release build (\`${tag}\`) is intended for testing and validation before a stable release.`
    : `Stable release \`${tag}\` of **SHARE ANY** — universal online and offline file sharing where receivers never need the app installed.`
}

## New Features
${bullet(features, "Initial or maintenance release with no tagged `feat:` commits since the previous tag.")}

## Improvements
${bullet(improvements, "General stability, packaging, and documentation updates.")}

## Bug Fixes
${bullet(fixes, "No tagged `fix:` commits in this range.")}
${other.length > 0 ? `\n## Other Changes\n${bullet(other, "")}\n` : ""}
## Supported Platforms
- **Android 7.0+ (API 24+)** — Native Kotlin & Jetpack Compose app (offline HTTP server, mDNS, Wi-Fi Direct, QR, online HTTPS client, APK/Split-APK/XAPK export)
- **Windows 10 / 11** — Tauri v2 desktop installers (\`.msi\`, \`.exe\`)
- **macOS (Apple Silicon & Intel)** — Tauri v2 desktop bundle (\`.dmg\`)
- **Linux** — Tauri v2 packages (\`.AppImage\`, \`.deb\`)
- **Any Modern Browser** — Zero-install Web Receiver (Chrome, Safari, Edge, Firefox)

## Download Links
| Platform | Asset | Size |
|---|---|---|
${downloadRows}

> Verify downloads using \`SHA256SUMS.txt\` attached to this release.

## Known Issues
- **Wi-Fi Direct** is supported on Android peer discovery only; macOS, iOS, and desktop browsers should use **Local Wi-Fi** or **Mobile Hotspot**.
- If Android release keystore secrets (\`ANDROID_KEYSTORE_BASE64\`, \`STORE_PASSWORD\`, \`KEY_PASSWORD\`) are not configured in repository Secrets, CI attaches a clearly labeled \`-debug.apk\` build instead of a release-signed APK.
- Desktop binaries are unsigned unless platform code-signing certificates are added to repository Secrets (SmartScreen / Gatekeeper may show standard prompts).
- Online internet-wide transfers require deploying the included \`web-receiver/server.js\` relay behind HTTPS.

## Installation Instructions
- **Android**: Download the \`.apk\`, verify its SHA-256 hash against \`SHA256SUMS.txt\`, and open it to install (allow installing from your browser/files app when prompted).
- **Windows**: Run the \`.msi\` or NSIS \`.exe\` installer.
- **macOS**: Open the \`.dmg\` and drag **SHARE ANY** into **Applications**.
- **Linux**: Make the \`.AppImage\` executable (\`chmod +x *.AppImage\`) or install the \`.deb\` with \`sudo dpkg -i *.deb\`.
- **Browser Receivers**: No installation required — scan the sender's QR code or open the local/HTTPS transfer link in any browser.
${compareLine}`;

fs.writeFileSync(outFile, markdown.trimEnd() + "\n", "utf8");
console.log(`Generated release notes at ${outFile} (${assets.length} asset(s), ${commits.length} commit(s)).`);
