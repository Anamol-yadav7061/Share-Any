// SHARE ANY — Deployable Online Web Receiver & Object Relay (Node.js)
// Zero external dependencies. Supports HTTP Range (206) resume, streaming disk I/O,
// SHA-256 verification, rate limiting, expiry cleanup, download limits, and optional passcode.
const http = require("node:http");
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");

const PORT = Number(process.env.PORT || 8080);
const STORAGE_DIR = process.env.STORAGE_DIR || path.join(__dirname, "uploads");
const MAX_FILE_BYTES = Number(process.env.MAX_FILE_BYTES || 500 * 1024 * 1024);
const PUBLIC_BASE_URL = (process.env.PUBLIC_BASE_URL || `http://localhost:${PORT}`).replace(/\/$/, "");

fs.mkdirSync(STORAGE_DIR, { recursive: true });
const sessions = new Map();
const rateMap = new Map();

function safeName(raw) {
  return String(raw || "file")
    .replace(/[^a-zA-Z0-9._\-() ]/g, "_")
    .trim()
    .slice(0, 180) || "file";
}

function sha256(str) {
  return crypto.createHash("sha256").update(str).digest("hex");
}

function checkRate(ip) {
  const now = Date.now();
  const list = (rateMap.get(ip) || []).filter((t) => now - t < 10_000);
  if (list.length >= 60) return false;
  list.push(now);
  rateMap.set(ip, list);
  return true;
}

setInterval(() => {
  const now = Date.now();
  for (const [id, meta] of sessions.entries()) {
    if (meta.expiresAt && now > meta.expiresAt) {
      try { fs.unlinkSync(meta.filePath); } catch {}
      sessions.delete(id);
    }
  }
}, 60_000).unref();

const server = http.createServer((req, res) => {
  const ip = req.socket.remoteAddress || "unknown";
  if (!checkRate(ip)) {
    res.writeHead(429, { "Content-Type": "text/plain" });
    return res.end("Rate limit exceeded.");
  }
  const url = new URL(req.url || "/", `http://localhost:${PORT}`);

  if (req.method === "GET" && (url.pathname === "/ping" || url.pathname === "/api/health")) {
    res.writeHead(200, { "Content-Type": "application/json" });
    return res.end(JSON.stringify({ app: "SHARE ANY", protocol: "v1", activeSessions: sessions.size }));
  }

  if (req.method === "POST" && url.pathname === "/api/upload") {
    const id = crypto.randomBytes(12).toString("base64url");
    const name = safeName(url.searchParams.get("name") || req.headers["x-file-name"]);
    const expiryMinutes = Math.max(5, Math.min(10080, Number(url.searchParams.get("expiryMinutes") || 60)));
    const downloadLimit = Math.max(0, Number(url.searchParams.get("downloadLimit") || 0));
    const passwordHash = String(req.headers["x-passcode-hash"] || "");
    const filePath = path.join(STORAGE_DIR, `${id}_${name}`);
    const out = fs.createWriteStream(filePath);
    const hasher = crypto.createHash("sha256");
    let total = 0;

    req.on("data", (chunk) => {
      total += chunk.length;
      if (total > MAX_FILE_BYTES) {
        req.destroy();
        out.destroy();
        try { fs.unlinkSync(filePath); } catch {}
        return;
      }
      hasher.update(chunk);
      out.write(chunk);
    });
    req.on("end", () => {
      out.end(() => {
        const digest = hasher.digest("hex");
        sessions.set(id, {
          id,
          name,
          size: total,
          filePath,
          sha256: digest,
          expiresAt: Date.now() + expiryMinutes * 60_000,
          downloadLimit,
          downloads: 0,
          passwordHash,
        });
        const downloadUrl = `${PUBLIC_BASE_URL}/d/${id}`;
        res.writeHead(200, { "Content-Type": "application/json" });
        res.end(JSON.stringify({ id, downloadUrl, size: total, sha256: digest }));
      });
    });
    return;
  }

  const dlMatch = url.pathname.match(/^\/d\/([A-Za-z0-9_-]+)(\/file)?$/);
  if (req.method === "GET" && dlMatch) {
    const meta = sessions.get(dlMatch[1]);
    if (!meta || (meta.expiresAt && Date.now() > meta.expiresAt)) {
      res.writeHead(404, { "Content-Type": "text/plain" });
      return res.end("Transfer expired or not found.");
    }
    const pass = url.searchParams.get("p") || "";
    if (meta.passwordHash && sha256(pass) !== meta.passwordHash) {
      res.writeHead(401, { "Content-Type": "text/html; charset=utf-8" });
      return res.end(`<!doctype html><head><title>SHARE ANY — Passcode Required</title><style>:root{--bg:#0B0C0E;--card:#191C21;--sec:#14161A;--border:#2C313A;--text:#F5F6F8;--sub:#A7ACB6;--btn:#F4F5F7;--bt:#0B0C0E}@media(prefers-color-scheme:light){:root{--bg:#F4F6FA;--card:#FFFFFF;--sec:#EDF1F7;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--btn:#1D63ED;--bt:#FFFFFF}}body{font-family:-apple-system,sans-serif;background:var(--bg);color:var(--text);display:flex;min-height:100vh;align-items:center;justify-content:center;margin:0;padding:16px}.card{max-width:380px;width:100%;background:var(--card);border:1px solid var(--border);border-radius:12px;padding:24px}input{width:100%;box-sizing:border-box;padding:10px 12px;border-radius:8px;border:1px solid var(--border);background:var(--sec);color:var(--text);margin-bottom:10px}button{width:100%;padding:11px 16px;border-radius:8px;border:0;background:var(--btn);color:var(--bt);font-weight:600;cursor:pointer}</style></head><body><form class="card"><div style="font-size:12px;letter-spacing:.12em;color:var(--sub);margin-bottom:6px">SHARE ANY</div><h2 style="margin:0 0 8px">Protected transfer</h2><p style="font-size:13px;color:var(--sub);margin:0 0 14px">Passcode required to unlock this file.</p><input name="p" type="password" placeholder="Enter passcode" required/><button>Unlock file</button></form></body>`);
    }
    if (!dlMatch[2]) {
      const q = pass ? `?p=${encodeURIComponent(pass)}` : "";
      const rem = meta.downloadLimit > 0 ? `${meta.downloads}/${meta.downloadLimit}` : "Unlimited";
      res.writeHead(200, { "Content-Type": "text/html; charset=utf-8" });
      return res.end(`<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1"><title>SHARE ANY</title><style>:root{--bg:#0B0C0E;--card:#191C21;--border:#2C313A;--text:#F5F6F8;--sub:#A7ACB6;--btn:#F4F5F7;--bt:#0B0C0E}@media(prefers-color-scheme:light){:root{--bg:#F4F6FA;--card:#FFFFFF;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--btn:#1D63ED;--bt:#FFFFFF}}body{font-family:-apple-system,sans-serif;background:var(--bg);color:var(--text);display:flex;min-height:100vh;align-items:center;justify-content:center;margin:0;padding:16px}.card{max-width:440px;width:100%;background:var(--card);border:1px solid var(--border);border-radius:12px;padding:24px}.brand{display:flex;align-items:center;gap:8px;font-size:12px;font-weight:700;letter-spacing:.12em;color:var(--sub)}.btn{display:inline-block;background:var(--btn);color:var(--bt);text-decoration:none;padding:11px 18px;border-radius:8px;font-weight:600;margin-top:14px}</style></head><body><div class="card"><div class="brand"><svg width="20" height="20" viewBox="0 0 100 100"><path d="M16 42L28 18H68V8L90 28L68 48V36H37L30 49Z" fill="var(--btn)"/><path d="M84 58L72 82H32V92L10 72L32 52V64H63L70 51Z" fill="var(--sub)"/></svg><span>SHARE ANY</span></div><h1 style="font-size:18px;margin:10px 0 6px">${meta.name.replace(/</g, "&lt;")}</h1><p style="font-size:13px;color:var(--sub);margin:0">${(meta.size / 1048576).toFixed(2)} MB &middot; Downloads ${rem} &middot; SHA-256 ${meta.sha256.slice(0, 12)}...</p><a class="btn" href="/d/${meta.id}/file${q}">Download file</a></div></body></html>`);
    }

    const range = req.headers.range;
    if (range && range.startsWith("bytes=")) {
      const [sStr, eStr] = range.replace("bytes=", "").split("-");
      const start = Math.max(0, Math.min(meta.size - 1, Number(sStr || 0)));
      const end = eStr ? Math.min(meta.size - 1, Number(eStr)) : meta.size - 1;
      res.writeHead(206, {
        "Content-Type": "application/octet-stream",
        "Content-Range": `bytes ${start}-${end}/${meta.size}`,
        "Accept-Ranges": "bytes",
        "Content-Length": end - start + 1,
        "Content-Disposition": `attachment; filename="${meta.name}"`,
        "X-SHA256": meta.sha256,
        "Cache-Control": "no-store",
      });
      return fs.createReadStream(meta.filePath, { start, end }).pipe(res);
    }

    if (meta.downloadLimit > 0 && meta.downloads >= meta.downloadLimit) {
      res.writeHead(403, { "Content-Type": "text/plain" });
      return res.end("Download limit reached.");
    }
    meta.downloads += 1;
    res.writeHead(200, {
      "Content-Type": "application/octet-stream",
      "Content-Disposition": `attachment; filename="${meta.name}"`,
      "Accept-Ranges": "bytes",
      "Content-Length": meta.size,
      "X-SHA256": meta.sha256,
      "Cache-Control": "no-store",
    });
    fs.createReadStream(meta.filePath).pipe(res);
    return;
  }

  res.writeHead(404, { "Content-Type": "text/plain" });
  res.end("Not found");
});

server.listen(PORT, () => console.log(`SHARE ANY Web Receiver listening on ${PUBLIC_BASE_URL}`));
