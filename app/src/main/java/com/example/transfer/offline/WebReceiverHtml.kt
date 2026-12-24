package com.example.transfer.offline

import com.example.core.FormatUtils

object WebReceiverHtml {
    data class ManifestFile(
        val id: String,
        val name: String,
        val size: Long,
        val mimeType: String,
        val category: String,
        val sha256: String,
    )

    fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")

    fun renderPasswordGate(deviceName: String, token: String, errorMsg: String = ""): String {
        val safeDevice = escapeHtml(deviceName)
        val safeError = if (errorMsg.isNotBlank()) {
            """<div class="err">${escapeHtml(errorMsg)}</div>"""
        } else ""
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>SHARE ANY — Passcode Required</title>
<style>
:root{--bg:#0B0C0E;--sec:#14161A;--card:#191C21;--border:#2C313A;--text:#F5F6F8;--sub:#A7ACB6;--muted:#6F7580;--btn:#F4F5F7;--btntext:#0B0C0E;}
@media (prefers-color-scheme: light){:root{--bg:#F4F6FA;--sec:#EDF1F7;--card:#FFFFFF;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--muted:#707A8B;--btn:#1D63ED;--btntext:#FFFFFF;}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;display:flex;min-height:100vh;align-items:center;justify-content:center;padding:20px}
.box{width:100%;max-width:380px;background:var(--card);border:1px solid var(--border);border-radius:14px;padding:28px}
.brand{font-weight:700;letter-spacing:.12em;font-size:13px;color:var(--sub);margin-bottom:6px}
h1{margin:0 0 8px;font-size:20px}p{margin:0 0 20px;color:var(--sub);font-size:14px;line-height:1.5}
input{width:100%;padding:12px 14px;border-radius:8px;border:1px solid var(--border);background:var(--sec);color:var(--text);font-size:15px;margin-bottom:12px}
button{width:100%;padding:12px;border:0;border-radius:8px;background:var(--btn);color:var(--btntext);font-weight:600;font-size:14px;cursor:pointer}
.err{margin-bottom:12px;padding:10px 12px;border-radius:8px;background:rgba(192,106,102,.15);border:1px solid rgba(192,106,102,.4);color:#C06A66;font-size:13px}
</style>
</head>
<body>
<div class="box">
  <div class="brand">SHARE ANY</div>
  <h1>Protected transfer</h1>
  <p>Enter the passcode shared by <strong>$safeDevice</strong> to access these files on your local network.</p>
  $safeError
  <form method="GET" action="/s/$token">
    <input type="password" name="p" placeholder="Enter passcode" autocomplete="off" required autofocus />
    <button type="submit">Unlock files</button>
  </form>
</div>
</body>
</html>"""
    }

    fun renderReceiverPage(
        deviceName: String,
        token: String,
        passcodeQuery: String,
        files: List<ManifestFile>,
        clipboardText: String,
        expiresAtMillis: Long,
        downloadLimit: Int,
        downloadsUsed: Int,
        allowUpload: Boolean,
        transferNote: String = "",
        quickCode: String = "",
    ): String {
        val safeDevice = escapeHtml(deviceName)
        val totalBytes = files.sumOf { it.size }
        val limitText = if (downloadLimit <= 0) "Unlimited" else "$downloadsUsed / $downloadLimit used"
        val expiryText = escapeHtml(FormatUtils.formatRemainingTime(expiresAtMillis))
        val passParam = if (passcodeQuery.isNotBlank()) "?p=${java.net.URLEncoder.encode(passcodeQuery, "UTF-8")}" else ""

        val fileRows = if (files.isEmpty()) {
            """<div class="empty">No files are currently queued from $safeDevice. You can still upload files below or copy shared text.</div>"""
        } else {
            files.joinToString("\n") { f ->
                val shortHash = if (f.sha256.length >= 12) "${f.sha256.take(12)}..." else "Pending"
                val dlUrl = "/s/$token/file/${f.id}$passParam"
                """<div class="file-row">
  <div class="file-meta">
    <div class="file-name">${escapeHtml(f.name)}</div>
    <div class="file-sub">${escapeHtml(f.category)} &middot; ${escapeHtml(FormatUtils.formatBytes(f.size))} &middot; <span class="mono">SHA-256 $shortHash</span></div>
  </div>
  <a class="btn-dl" href="$dlUrl" download="${escapeHtml(f.name)}">Download</a>
</div>"""
            }
        }

        val noteBlock = if (transferNote.isNotBlank()) {
            """<section class="card">
  <div class="sec-head"><span>SENDER NOTE</span></div>
  <div style="font-size:14px;white-space:pre-wrap;word-break:break-word;">${escapeHtml(transferNote)}</div>
</section>"""
        } else ""

        val clipBlock = """<section class="card">
  <div class="sec-head"><span>UNIVERSAL CLIPBOARD</span>${if (clipboardText.isNotBlank()) """<button class="btn-ghost" onclick="copyClip()">Copy</button>""" else ""}</div>
  ${if (clipboardText.isNotBlank()) """<pre class="clip" id="clipText">${escapeHtml(clipboardText)}</pre>""" else """<div class="empty">No clipboard text shared yet.</div>"""}
  <div style="display:flex;gap:8px;margin-top:10px;">
    <input id="clipPush" type="text" placeholder="Send text or link to ${safeDevice}..." style="flex:1;padding:9px 12px;border-radius:8px;border:1px solid var(--border);background:var(--sec);color:var(--text);font-size:13px;" />
    <button class="btn-ghost" onclick="pushClip()">Send</button>
  </div>
  <div id="clipStatus" style="font-size:11px;color:var(--muted);margin-top:6px;"></div>
</section>"""

        val uploadBlock = if (allowUpload) {
            """<section class="card">
  <div class="sec-head"><span>SEND TO ${safeDevice.uppercase()}</span><span class="badge">Browser &rarr; Android</span></div>
  <p class="hint">Select or drop files to send directly over local Wi-Fi. No app required.</p>
  <label class="dropzone" id="dropzone">
    <input type="file" id="fileInput" multiple hidden />
    <span>Choose files or drag &amp; drop here</span>
  </label>
  <div id="uploadList"></div>
</section>"""
        } else ""

        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>SHARE ANY — Local Receiver</title>
<style>
:root{--bg:#0B0C0E;--sec:#14161A;--card:#191C21;--border:#2C313A;--text:#F5F6F8;--sub:#A7ACB6;--muted:#6F7580;--btn:#F4F5F7;--btntext:#0B0C0E;--ok:#4FB27A;--bar:#D6DAE2;}
body.light{--bg:#F4F6FA;--sec:#EDF1F7;--card:#FFFFFF;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--muted:#707A8B;--btn:#1D63ED;--btntext:#FFFFFF;--ok:#1B8A57;--bar:#2563EB;}
@media (prefers-color-scheme: light){body:not(.dark){--bg:#F4F6FA;--sec:#EDF1F7;--card:#FFFFFF;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--muted:#707A8B;--btn:#1D63ED;--btntext:#FFFFFF;--ok:#1B8A57;--bar:#2563EB;}}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;line-height:1.45}
.wrap{max-width:720px;margin:0 auto;padding:20px 16px 48px}
header{display:flex;align-items:center;justify-content:space-between;gap:12px;margin-bottom:20px;padding-bottom:14px;border-bottom:1px solid var(--border)}
.brand{display:flex;align-items:center;gap:10px;font-weight:700;letter-spacing:.1em;font-size:15px}
.dot{width:8px;height:8px;border-radius:50%;background:var(--ok);display:inline-block}
.btn-ghost{background:transparent;border:1px solid var(--border);color:var(--sub);padding:6px 12px;border-radius:8px;font-size:12px;cursor:pointer}
.card{background:var(--card);border:1px solid var(--border);border-radius:12px;padding:18px;margin-bottom:14px}
.meta-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px;margin-top:12px}
.metric{background:var(--sec);border:1px solid var(--border);border-radius:8px;padding:10px 12px}
.metric .k{font-size:11px;color:var(--muted);text-transform:uppercase;letter-spacing:.06em}
.metric .v{font-size:13px;font-weight:600;margin-top:2px}
.sec-head{display:flex;align-items:center;justify-content:space-between;font-size:11px;font-weight:600;letter-spacing:.08em;color:var(--muted);margin-bottom:12px}
.badge{padding:3px 8px;border:1px solid var(--border);border-radius:6px;font-size:11px;color:var(--sub);letter-spacing:0}
.file-row{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:12px 0;border-top:1px solid var(--border)}
.file-row:first-of-type{border-top:0;padding-top:0}
.file-meta{min-width:0;flex:1}
.file-name{font-weight:600;font-size:14px;word-break:break-word}
.file-sub{font-size:12px;color:var(--sub);margin-top:3px}
.mono{font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:11px;color:var(--muted)}
.btn-dl{flex-shrink:0;text-decoration:none;background:var(--btn);color:var(--btntext);padding:9px 14px;border-radius:8px;font-size:13px;font-weight:600}
.empty{color:var(--sub);font-size:13px;padding:8px 0}
.clip{margin:0;white-space:pre-wrap;word-break:break-word;background:var(--sec);border:1px solid var(--border);border-radius:8px;padding:12px;font-family:ui-monospace,SFMono-Regular,Menlo,monospace;font-size:13px}
.hint{margin:0 0 12px;font-size:13px;color:var(--sub)}
.dropzone{display:block;border:1px dashed var(--border);background:var(--sec);border-radius:10px;padding:24px;text-align:center;color:var(--sub);font-size:14px;cursor:pointer}
.dropzone.drag{border-color:var(--text);color:var(--text)}
.up-item{margin-top:10px;padding:10px 12px;border:1px solid var(--border);border-radius:8px;background:var(--sec);font-size:12px}
.bar{height:4px;background:var(--border);border-radius:4px;margin-top:6px;overflow:hidden}
.bar > i{display:block;height:100%;background:var(--bar);width:0%}
footer{margin-top:20px;font-size:12px;color:var(--muted);text-align:center}
</style>
</head>
<body>
<div class="wrap">
  <header>
    <div class="brand">
      <svg width="24" height="24" viewBox="0 0 100 100" aria-hidden="true"><path d="M16 42L28 18H68V8L90 28L68 48V36H37L30 49Z" fill="var(--btn)"/><path d="M84 58L72 82H32V92L10 72L32 52V64H63L70 51Z" fill="var(--sub)"/></svg>
      <span>SHARE ANY</span>
      <span class="dot" title="Online"></span>
    </div>
    <button class="btn-ghost" onclick="toggleTheme()">Theme</button>
  </header>

  <section class="card">
    <div style="font-size:16px;font-weight:600;">From $safeDevice</div>
    <div style="font-size:13px;color:var(--sub);margin-top:2px;">Offline local-network session &middot; No internet required &middot; Files are never auto-executed</div>
    <div class="meta-grid">
      <div class="metric"><div class="k">Files</div><div class="v">${files.size} (${escapeHtml(FormatUtils.formatBytes(totalBytes))})</div></div>
      <div class="metric"><div class="k">Connection</div><div class="v">Local Wi-Fi / LAN</div></div>
      <div class="metric"><div class="k">Expiration</div><div class="v">$expiryText</div></div>
      <div class="metric"><div class="k">Downloads</div><div class="v">$limitText</div></div>
      ${if (quickCode.isNotBlank()) """<div class="metric"><div class="k">Receive Code</div><div class="v mono">${escapeHtml(quickCode)}</div></div>""" else ""}
    </div>
  </section>

  $noteBlock

  <section class="card">
    <div class="sec-head"><span>AVAILABLE FILES</span><span class="badge">HTTP Range Resume</span></div>
    $fileRows
  </section>

  $clipBlock
  $uploadBlock

  <footer>SHARE ANY Local Receiver &middot; SHA-256 verified &middot; Direct peer-to-browser transfer</footer>
</div>
<script>
const token = ${jsonQuote(token)};
const passParam = ${jsonQuote(passParam)};
function toggleTheme(){
  const b = document.body;
  if(b.classList.contains('light')){b.classList.remove('light');b.classList.add('dark');}
  else{b.classList.remove('dark');b.classList.add('light');}
}
function copyClip(){
  const el = document.getElementById('clipText');
  if(!el) return;
  navigator.clipboard && navigator.clipboard.writeText(el.innerText);
}
function pushClip(){
  const inp = document.getElementById('clipPush');
  const st = document.getElementById('clipStatus');
  if(!inp || !inp.value.trim()) return;
  fetch('/s/'+token+'/clipboard'+passParam, {
    method:'POST',
    headers:{'Content-Type':'text/plain; charset=utf-8'},
    body: inp.value.trim()
  }).then(r=>{
    if(st) st.textContent = r.ok ? 'Sent to '+${jsonQuote(deviceName)}+' clipboard.' : 'Clipboard sync disabled or rejected ('+r.status+').';
    if(r.ok) inp.value='';
  }).catch(()=>{if(st) st.textContent='Could not reach device.';});
}
const input = document.getElementById('fileInput');
const dz = document.getElementById('dropzone');
const list = document.getElementById('uploadList');
if(dz && input){
  ['dragenter','dragover'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.add('drag');}));
  ['dragleave','drop'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.remove('drag');}));
  dz.addEventListener('drop',e=>{if(e.dataTransfer&&e.dataTransfer.files) uploadFiles(e.dataTransfer.files);});
  input.addEventListener('change',e=>{if(e.target.files) uploadFiles(e.target.files);});
}
function uploadFiles(files){
  Array.from(files).forEach(file=>{
    const item = document.createElement('div');
    item.className='up-item';
    item.innerHTML='<div style="display:flex;justify-content:space-between;gap:8px;"><strong>'+file.name.replace(/</g,'&lt;')+'</strong><span class="st">Starting...</span></div><div class="bar"><i></i></div>';
    list.prepend(item);
    const st = item.querySelector('.st');
    const bar = item.querySelector('.bar > i');
    const xhr = new XMLHttpRequest();
    const sep = passParam ? '&' : '?';
    xhr.open('POST', '/s/'+token+'/upload'+passParam+sep+'name='+encodeURIComponent(file.name), true);
    const start = Date.now();
    xhr.upload.onprogress = e => {
      if(e.lengthComputable){
        const pct = Math.round((e.loaded/e.total)*100);
        const dt = Math.max(0.1, (Date.now()-start)/1000);
        const mbps = (e.loaded/1048576/dt).toFixed(1);
        bar.style.width = pct+'%';
        st.textContent = pct+'% · '+mbps+' MB/s';
      }
    };
    xhr.onload = () => {
      if(xhr.status>=200 && xhr.status<300){bar.style.width='100%';st.textContent='Sent & verified';}
      else{st.textContent='Failed ('+xhr.status+')';}
    };
    xhr.onerror = () => {st.textContent='Connection interrupted';};
    xhr.setRequestHeader('Content-Type', file.type || 'application/octet-stream');
    xhr.send(file);
  });
}
</script>
</body>
</html>"""
    }

    fun renderDropzonePage(
        deviceName: String,
        dropToken: String,
        maxSizeMb: Int,
        allowedCategories: Set<String>,
    ): String {
        val safeDevice = escapeHtml(deviceName)
        val filterText = if (allowedCategories.isEmpty()) "All standard file types" else allowedCategories.sorted().joinToString(", ")
        return """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1" />
<title>SHARE ANY — Public Dropzone</title>
<style>
:root{--bg:#0B0C0E;--sec:#14161A;--card:#191C21;--border:#2C313A;--text:#F5F6F8;--sub:#A7ACB6;--muted:#6F7580;--bar:#D6DAE2;}
@media (prefers-color-scheme: light){:root{--bg:#F4F6FA;--sec:#EDF1F7;--card:#FFFFFF;--border:#DCE2EC;--text:#111827;--sub:#4B5565;--muted:#707A8B;--bar:#2563EB;}}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif;display:flex;min-height:100vh;align-items:center;justify-content:center;padding:20px}
.box{width:100%;max-width:460px;background:var(--card);border:1px solid var(--border);border-radius:14px;padding:24px}
.brand{font-weight:700;letter-spacing:.12em;font-size:12px;color:var(--muted)}
h1{margin:6px 0 6px;font-size:20px}p{margin:0 0 14px;color:var(--sub);font-size:13px;line-height:1.5}
.meta{font-size:12px;color:var(--muted);margin-bottom:14px;padding:10px;border-radius:8px;background:var(--sec);border:1px solid var(--border)}
.dz{display:block;border:1px dashed var(--border);background:var(--sec);border-radius:10px;padding:28px 18px;text-align:center;color:var(--sub);font-size:14px;cursor:pointer}
.dz.drag{border-color:var(--text);color:var(--text)}
.up{margin-top:10px;padding:10px;border:1px solid var(--border);border-radius:8px;background:var(--sec);font-size:12px}
.bar{height:4px;background:var(--border);border-radius:4px;margin-top:6px;overflow:hidden}.bar>i{display:block;height:100%;background:var(--bar);width:0%}
</style>
</head>
<body>
<div class="box">
  <div class="brand">SHARE ANY &middot; DROP-ONLY</div>
  <h1>Drop files for $safeDevice</h1>
  <p>Upload-only dropzone. Private files on $safeDevice are never listed or visible here. All uploads wait for approval in Shared Inbox.</p>
  <div class="meta">Max file size: ${maxSizeMb} MB &middot; Allowed: ${escapeHtml(filterText)}</div>
  <label class="dz" id="dz"><input type="file" id="fi" multiple hidden />Choose files or drag &amp; drop here</label>
  <div id="ul"></div>
</div>
<script>
const dt = ${jsonQuote(dropToken)};
const dz = document.getElementById('dz'), fi = document.getElementById('fi'), ul = document.getElementById('ul');
['dragenter','dragover'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.add('drag');}));
['dragleave','drop'].forEach(ev=>dz.addEventListener(ev,e=>{e.preventDefault();dz.classList.remove('drag');}));
dz.addEventListener('drop',e=>{if(e.dataTransfer&&e.dataTransfer.files) go(e.dataTransfer.files);});
fi.addEventListener('change',e=>{if(e.target.files) go(e.target.files);});
function go(files){
  Array.from(files).forEach(f=>{
    const d=document.createElement('div'); d.className='up';
    d.innerHTML='<div style="display:flex;justify-content:space-between;gap:8px;"><strong>'+f.name.replace(/</g,'&lt;')+'</strong><span class="s">Sending...</span></div><div class="bar"><i></i></div>';
    ul.prepend(d);
    const s=d.querySelector('.s'), b=d.querySelector('.bar>i'), xhr=new XMLHttpRequest();
    xhr.open('POST','/drop/'+dt+'/upload?name='+encodeURIComponent(f.name),true);
    xhr.upload.onprogress=e=>{if(e.lengthComputable){const p=Math.round(e.loaded/e.total*100);b.style.width=p+'%';s.textContent=p+'%';}};
    xhr.onload=()=>{if(xhr.status>=200&&xhr.status<300){b.style.width='100%';s.textContent='Queued for approval';}else{s.textContent='Rejected ('+xhr.status+')';}};
    xhr.onerror=()=>{s.textContent='Network error';};
    xhr.setRequestHeader('Content-Type',f.type||'application/octet-stream');
    xhr.send(f);
  });
}
</script>
</body>
</html>"""
    }

    private fun jsonQuote(s: String): String =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
}
