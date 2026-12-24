#!/usr/bin/env node
// Updates only the bounded release download section and badge URLs in README.md
// using actual metadata fetched from the GitHub latest stable release API.
import fs from "node:fs";

function parseArgs(argv) {
  const args = {};
  for (let i = 2; i < argv.length; i += 2) {
    args[argv[i].replace(/^--/, "")] = argv[i + 1] ?? "";
  }
  return args;
}

function formatSize(bytes) {
  if (!Number.isFinite(bytes) || bytes <= 0) return "—";
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

function platformLabel(name) {
  const low = name.toLowerCase();
  if (low.endsWith(".apk")) return "Android (`.apk`)";
  if (low.endsWith(".msi")) return "Windows Installer (`.msi`)";
  if (low.endsWith(".exe")) return "Windows Setup (`.exe`)";
  if (low.endsWith(".dmg")) return "macOS Disk Image (`.dmg`)";
  if (low.endsWith(".appimage")) return "Linux Portable (`.AppImage`)";
  if (low.endsWith(".deb")) return "Linux Debian/Ubuntu (`.deb`)";
  if (low.includes("sha256")) return "SHA-256 Checksums";
  return "Release Asset";
}

const args = parseArgs(process.argv);
const readmePath = args.readme || "README.md";
const releasePath = args.release || "latest-release.json";
const repo = args.repo || "";

const release = JSON.parse(fs.readFileSync(releasePath, "utf8"));
if (!release || !release.tag_name) {
  throw new Error("Invalid release metadata JSON: missing tag_name.");
}

const tag = release.tag_name;
const publishedDate = (release.published_at || "").slice(0, 10) || "unknown date";
const releaseUrl = release.html_url || (repo ? `https://github.com/${repo}/releases/tag/${tag}` : "");
const assets = Array.isArray(release.assets) ? release.assets : [];

const rows =
  assets.length > 0
    ? assets
        .map((a) => `| ${platformLabel(a.name)} | [\`${a.name}\`](${a.browser_download_url}) | ${formatSize(a.size)} |`)
        .join("\n")
    : "| Pending | No binary assets attached to this release yet | — |";

const block = [
  "<!-- RELEASE_SECTION_START -->",
  `**Latest Stable Release:** [${tag}](${releaseUrl}) · Released on \`${publishedDate}\``,
  "",
  "| Platform | Download Asset | Size |",
  "|---|---|---|",
  rows,
  "",
  `> Always verify downloaded packages against \`SHA256SUMS.txt\`. View all versions on the [Releases page](https://github.com/${repo}/releases).`,
  "<!-- RELEASE_SECTION_END -->",
].join("\n");

let content = fs.readFileSync(readmePath, "utf8");
if (repo) {
  content = content.replaceAll("OWNER/SHARE-ANY", repo);
}

const startMarker = "<!-- RELEASE_SECTION_START -->";
const endMarker = "<!-- RELEASE_SECTION_END -->";
const startIdx = content.indexOf(startMarker);
const endIdx = content.indexOf(endMarker);

if (startIdx === -1 || endIdx === -1 || endIdx <= startIdx) {
  throw new Error("README.md is missing RELEASE_SECTION_START / RELEASE_SECTION_END markers.");
}

const updated = content.slice(0, startIdx) + block + content.slice(endIdx + endMarker.length);
fs.writeFileSync(readmePath, updated, "utf8");
console.log(`Updated ${readmePath} with real release ${tag} (${assets.length} asset(s)).`);
