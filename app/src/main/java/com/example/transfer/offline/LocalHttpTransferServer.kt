package com.example.transfer.offline

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.example.core.FormatUtils
import com.example.core.NetworkDiagnostics
import com.example.core.ReceiverApprovalRule
import com.example.core.TransferTelemetryAnalyzer
import com.example.data.FileCategory
import com.example.data.InboxItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class SharedFileItem(
    val id: String,
    val uri: Uri,
    val name: String,
    val size: Long,
    val mimeType: String,
    val category: FileCategory,
    val sha256: String = "",
    val hashing: Boolean = false,
)

data class PeerTransferProgress(
    val id: String,
    val fileId: String,
    val fileName: String,
    val peerAddress: String,
    val peerLabel: String,
    val direction: String, // "OUT" | "IN"
    val totalBytes: Long,
    val bytesTransferred: Long,
    val speedBytesPerSec: Double,
    val peakSpeedBytesPerSec: Double = 0.0,
    val durationMillis: Long = 0L,
    val status: String, // "Transferring" | "Completed" | "Paused" | "Failed" | "Cancelled"
    val sha256: String = "",
    val localPath: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

data class OfflineServerSnapshot(
    val running: Boolean = false,
    val port: Int = 0,
    val token: String = "",
    val dropzoneToken: String = "",
    val dropzoneUrl: String = "",
    val primaryUrl: String = "",
    val alternateUrls: List<String> = emptyList(),
    val primaryLabel: String = "",
    val expiresAtMillis: Long = 0L,
    val downloadLimit: Int = 0,
    val downloadsUsed: Int = 0,
    val passwordProtected: Boolean = false,
    val connectedPeers: List<String> = emptyList(),
    val activeTransfers: List<PeerTransferProgress> = emptyList(),
    val transferNote: String = "",
    val quickCode: String = "",
    val error: String = "",
)

/**
 * Multi-threaded embedded HTTP/1.1 transfer server for true offline transfers over
 * Local Wi-Fi, Hotspot, or Wi-Fi Direct.
 * Streams files in 64 KB chunks with HTTP Range (206) resume support.
 */
class LocalHttpTransferServer(private val context: Context) {
    private val _state = MutableStateFlow(OfflineServerSnapshot())
    val state: StateFlow<OfflineServerSnapshot> = _state.asStateFlow()

    private val sharedFiles = ConcurrentHashMap<String, SharedFileItem>()
    private val orderedIds = mutableListOf<String>()
    private val activeSockets = ConcurrentHashMap<String, Socket>()
    private val rateWindow = ConcurrentHashMap<String, MutableList<Long>>()
    private val connectedPeerSet = ConcurrentHashMap.newKeySet<String>()
    private val downloadsCounter = AtomicInteger(0)
    private val runningFlag = AtomicBoolean(false)

    @Volatile private var serverSocket: ServerSocket? = null
    @Volatile private var executor: ExecutorService? = null
    @Volatile private var sessionToken: String = ""
    @Volatile private var sessionPasscodeHash: String = ""
    @Volatile private var deviceName: String = "Android Device"
    @Volatile private var clipboardText: String = ""
    @Volatile private var expiresAtMillis: Long = 0L
    @Volatile private var downloadLimit: Int = 0
    @Volatile private var allowUpload: Boolean = true
    @Volatile private var maxConcurrentTransfers: Int = 3
    @Volatile private var bandwidthLimitKbps: Int = 0
    @Volatile private var autoOrganizeReceived: Boolean = true
    @Volatile private var transferNote: String = ""
    @Volatile private var quickCode: String = ""
    @Volatile private var dropzoneToken: String = ""
    @Volatile private var dropzoneEnabled: Boolean = false
    @Volatile private var dropzoneMaxSizeMb: Int = 50
    @Volatile private var dropzoneAllowedCategories: Set<String> = emptySet()
    @Volatile private var approvalRule: ReceiverApprovalRule = ReceiverApprovalRule.TRUSTED_ONLY
    @Volatile private var lanClipboardSyncEnabled: Boolean = true
    @Volatile private var trustedLabels: Set<String> = emptySet()
    @Volatile private var transferSlots: Semaphore = Semaphore(3, true)
    @Volatile private var onUploadCompleted: ((PeerTransferProgress) -> Unit)? = null
    @Volatile private var onDownloadCompleted: ((PeerTransferProgress) -> Unit)? = null
    @Volatile private var onInboxPending: ((InboxItem) -> Unit)? = null
    @Volatile private var onClipboardReceived: ((String, String) -> Unit)? = null
    @Volatile private var onPairingRequested: ((String, String) -> Boolean)? = null
    @Volatile private var onRemoteAuthorized: ((String) -> String?)? = null
    @Volatile private var onRemoteCommand: ((String, String, String) -> String)? = null

    fun setExtendedCallbacks(
        onInboxPending: (InboxItem) -> Unit,
        onClipboardReceived: (text: String, peerLabel: String) -> Unit,
        onPairingRequested: (code: String, deviceName: String) -> Boolean,
        onRemoteAuthorized: (tokenHash: String) -> String?,
        onRemoteCommand: (deviceName: String, action: String, targetId: String) -> String,
    ) {
        this.onInboxPending = onInboxPending
        this.onClipboardReceived = onClipboardReceived
        this.onPairingRequested = onPairingRequested
        this.onRemoteAuthorized = onRemoteAuthorized
        this.onRemoteCommand = onRemoteCommand
    }

    fun updateSecurityAndDropzonePolicy(
        approvalRule: ReceiverApprovalRule,
        lanClipboardSync: Boolean,
        dropzoneEnabled: Boolean,
        dropzoneMaxSizeMb: Int,
        dropzoneAllowedCategories: Set<String>,
        trustedNames: Set<String>,
    ) {
        this.approvalRule = approvalRule
        this.lanClipboardSyncEnabled = lanClipboardSync
        this.dropzoneEnabled = dropzoneEnabled
        this.dropzoneMaxSizeMb = dropzoneMaxSizeMb.coerceIn(5, 500)
        this.dropzoneAllowedCategories = dropzoneAllowedCategories
        this.trustedLabels = trustedNames.map { it.lowercase() }.toSet()
        if (dropzoneEnabled && dropzoneToken.isBlank()) {
            dropzoneToken = FormatUtils.generateShortCode(14).lowercase()
        }
        if (runningFlag.get()) {
            val base = _state.value.primaryUrl.substringBefore("/s/")
            val dzUrl = if (dropzoneEnabled && base.isNotBlank()) "$base/drop/$dropzoneToken" else ""
            _state.update { it.copy(dropzoneToken = dropzoneToken, dropzoneUrl = dzUrl) }
        }
    }

    fun updateTransferPolicy(
        maxConcurrent: Int,
        bandwidthLimitKbps: Int,
        autoOrganize: Boolean,
    ) {
        val clamped = maxConcurrent.coerceIn(1, 6)
        if (clamped != maxConcurrentTransfers) {
            maxConcurrentTransfers = clamped
            transferSlots = Semaphore(clamped, true)
        }
        this.bandwidthLimitKbps = bandwidthLimitKbps.coerceAtLeast(0)
        this.autoOrganizeReceived = autoOrganize
    }

    fun setCallbacks(
        onDownloadDone: (PeerTransferProgress) -> Unit,
        onUploadDone: (PeerTransferProgress) -> Unit,
    ) {
        this.onDownloadCompleted = onDownloadDone
        this.onUploadCompleted = onUploadDone
    }

    fun updateSharedFiles(files: List<SharedFileItem>) {
        synchronized(orderedIds) {
            sharedFiles.clear()
            orderedIds.clear()
            files.forEach {
                sharedFiles[it.id] = it
                orderedIds.add(it.id)
            }
        }
    }

    fun updateClipboard(text: String) {
        clipboardText = text.take(10_000)
    }

    fun start(
        senderDeviceName: String,
        expiryMinutes: Int,
        maxDownloads: Int,
        passcode: String,
        enableUpload: Boolean = true,
        note: String = "",
        receiveCode: String = "",
    ): OfflineServerSnapshot {
        transferNote = note.trim().take(400)
        quickCode = receiveCode.trim().take(12).ifBlank { FormatUtils.generateShortCode(6) }
        if (runningFlag.get()) {
            deviceName = senderDeviceName.ifBlank { deviceName }
            expiresAtMillis = if (expiryMinutes > 0) System.currentTimeMillis() + expiryMinutes * 60_000L else 0L
            downloadLimit = maxDownloads.coerceAtLeast(0)
            sessionPasscodeHash = if (passcode.isNotBlank()) FormatUtils.sha256String(passcode) else ""
            allowUpload = enableUpload
            refreshAddresses()
            return _state.value
        }

        deviceName = senderDeviceName.ifBlank { "Android Device" }
        sessionToken = FormatUtils.generateSecureToken(20)
        sessionPasscodeHash = if (passcode.isNotBlank()) FormatUtils.sha256String(passcode) else ""
        expiresAtMillis = if (expiryMinutes > 0) System.currentTimeMillis() + expiryMinutes * 60_000L else 0L
        downloadLimit = maxDownloads.coerceAtLeast(0)
        allowUpload = enableUpload
        downloadsCounter.set(0)
        connectedPeerSet.clear()
        rateWindow.clear()

        val addresses = FormatUtils.getLocalIpv4Addresses()
        val chosenPort = listOf(8787, 8788, 8888, 0).firstNotNullOfOrNull { p ->
            runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", p), 32)
                }
            }.getOrNull()
        }

        if (chosenPort == null) {
            val err = OfflineServerSnapshot(error = "Unable to bind local transfer port.")
            _state.value = err
            return err
        }

        serverSocket = chosenPort
        runningFlag.set(true)
        val pool = Executors.newCachedThreadPool()
        executor = pool

        val localPort = chosenPort.localPort
        val urls = addresses.map { "http://${it.ip}:$localPort/s/$sessionToken" }
        val primary = urls.firstOrNull() ?: "http://127.0.0.1:$localPort/s/$sessionToken"
        val primaryLabel = addresses.firstOrNull()?.label ?: "Loopback (connect to Wi-Fi or Hotspot)"

        if (dropzoneEnabled && dropzoneToken.isBlank()) {
            dropzoneToken = FormatUtils.generateShortCode(14).lowercase()
        }
        val baseOrigin = primary.substringBefore("/s/")
        val dzUrl = if (dropzoneEnabled && dropzoneToken.isNotBlank()) "$baseOrigin/drop/$dropzoneToken" else ""

        _state.value = OfflineServerSnapshot(
            running = true,
            port = localPort,
            token = sessionToken,
            dropzoneToken = dropzoneToken,
            dropzoneUrl = dzUrl,
            primaryUrl = primary,
            alternateUrls = if (urls.size > 1) urls.drop(1) else emptyList(),
            primaryLabel = primaryLabel,
            expiresAtMillis = expiresAtMillis,
            downloadLimit = downloadLimit,
            downloadsUsed = 0,
            passwordProtected = sessionPasscodeHash.isNotBlank(),
            connectedPeers = emptyList(),
            activeTransfers = emptyList(),
            transferNote = transferNote,
            quickCode = quickCode,
        )

        pool.execute {
            while (runningFlag.get()) {
                val client = runCatching { chosenPort.accept() }.getOrNull() ?: break
                pool.execute { handleClient(client) }
            }
        }
        return _state.value
    }

    fun refreshAddresses() {
        val port = serverSocket?.localPort ?: return
        if (!runningFlag.get()) return
        val addresses = FormatUtils.getLocalIpv4Addresses()
        val urls = addresses.map { "http://${it.ip}:$port/s/$sessionToken" }
        val primary = urls.firstOrNull() ?: "http://127.0.0.1:$port/s/$sessionToken"
        val baseOrigin = primary.substringBefore("/s/")
        val dzUrl = if (dropzoneEnabled && dropzoneToken.isNotBlank()) "$baseOrigin/drop/$dropzoneToken" else ""
        _state.update {
            it.copy(
                primaryUrl = primary,
                dropzoneToken = dropzoneToken,
                dropzoneUrl = dzUrl,
                alternateUrls = if (urls.size > 1) urls.drop(1) else emptyList(),
                primaryLabel = addresses.firstOrNull()?.label ?: "Loopback (connect to Wi-Fi or Hotspot)",
                expiresAtMillis = expiresAtMillis,
                downloadLimit = downloadLimit,
                passwordProtected = sessionPasscodeHash.isNotBlank(),
                transferNote = transferNote,
                quickCode = quickCode,
            )
        }
    }

    fun cancelTransfer(transferId: String) {
        activeSockets.remove(transferId)?.let { runCatching { it.close() } }
        updateTransfer(transferId) { it.copy(status = "Cancelled", speedBytesPerSec = 0.0) }
    }

    fun stop() {
        runningFlag.set(false)
        activeSockets.values.forEach { runCatching { it.close() } }
        activeSockets.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        executor?.shutdownNow()
        executor = null
        _state.value = OfflineServerSnapshot(running = false)
    }

    private fun checkRateLimit(clientIp: String): Boolean {
        val now = System.currentTimeMillis()
        val list = rateWindow.computeIfAbsent(clientIp) { mutableListOf() }
        synchronized(list) {
            list.removeAll { now - it > 10_000L }
            if (list.size >= 80) return false
            list.add(now)
            return true
        }
    }

    private fun handleClient(socket: Socket) {
        val clientIp = socket.inetAddress?.hostAddress ?: "unknown"
        socket.soTimeout = 30_000
        try {
            if (!checkRateLimit(clientIp)) {
                sendSimpleResponse(socket.getOutputStream(), 429, "Too Many Requests", "Rate limit exceeded.")
                return
            }

            val input = BufferedInputStream(socket.getInputStream())
            val output = BufferedOutputStream(socket.getOutputStream())
            val requestLine = readAsciiLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) {
                sendSimpleResponse(output, 400, "Bad Request", "Malformed HTTP request.")
                return
            }
            val method = parts[0].uppercase()
            val fullTarget = parts[1]
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }

            val peerLabel = parsePeerLabel(headers["user-agent"].orEmpty(), clientIp)
            val path = fullTarget.substringBefore('?')
            val query = parseQuery(fullTarget.substringAfter('?', ""))

            // Health ping for Share Any LAN discovery
            if (path == "/ping") {
                sendJson(output, 200, """{"app":"SHARE ANY","device":"${escapeJson(deviceName)}","files":${sharedFiles.size},"dropzone":$dropzoneEnabled}""")
                return
            }

            // One-time secure pairing request (consumes single-use ticket, queues explicit user approval)
            if (method == "POST" && path == "/pair") {
                val contentLen = (headers["content-length"]?.toIntOrNull() ?: 0).coerceIn(0, 1024)
                val body = readFixedString(input, contentLen)
                val code = query["code"].orEmpty().ifBlank { body.substringBefore('|').trim() }
                val remoteName = query["device"].orEmpty().ifBlank { body.substringAfter('|', peerLabel).trim() }.take(60)
                val accepted = onPairingRequested?.invoke(code, remoteName) ?: false
                if (accepted) {
                    sendJson(output, 202, """{"ok":true,"status":"awaiting_approval","message":"Approve this device on ${escapeJson(deviceName)}."}""")
                } else {
                    sendSimpleResponse(output, 403, "Forbidden", "Pairing code invalid, expired, or already used.")
                }
                return
            }

            // Authorized remote transfer control (requires paired device grant with REMOTE_CONTROL scope)
            if (method == "POST" && path == "/remote") {
                val bearer = headers["authorization"].orEmpty().removePrefix("Bearer ").trim()
                if (bearer.isBlank()) {
                    sendSimpleResponse(output, 401, "Unauthorized", "Missing paired device token.")
                    return
                }
                val hash = FormatUtils.sha256String(bearer)
                val authorizedDevice = onRemoteAuthorized?.invoke(hash)
                if (authorizedDevice == null) {
                    sendSimpleResponse(output, 403, "Forbidden", "Device not authorized for remote transfer control.")
                    return
                }
                val action = query["action"].orEmpty().lowercase()
                val targetId = query["id"].orEmpty()
                val result = onRemoteCommand?.invoke(authorizedDevice, action, targetId) ?: "No handler"
                sendJson(output, 200, """{"ok":true,"action":"${escapeJson(action)}","result":"${escapeJson(result)}"}""")
                return
            }

            // Isolated Secure Public Upload Dropzone (drop-only, zero access to private files or listing)
            if (dropzoneEnabled && dropzoneToken.isNotBlank() && path.startsWith("/drop/$dropzoneToken")) {
                val dzSub = path.removePrefix("/drop/$dropzoneToken")
                when {
                    method == "GET" && (dzSub.isEmpty() || dzSub == "/") -> {
                        val html = WebReceiverHtml.renderDropzonePage(
                            deviceName = deviceName,
                            dropToken = dropzoneToken,
                            maxSizeMb = dropzoneMaxSizeMb,
                            allowedCategories = dropzoneAllowedCategories,
                        )
                        sendHtml(output, 200, "OK", html)
                    }
                    method == "POST" && dzSub == "/upload" -> {
                        val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
                        val rawName = query["name"] ?: "drop_${System.currentTimeMillis()}"
                        receiveBrowserUpload(
                            socket = socket,
                            input = input,
                            output = output,
                            rawName = rawName,
                            contentLength = contentLength,
                            peerLabel = peerLabel,
                            clientIp = clientIp,
                            sourceRoute = "DROPZONE",
                            isTrustedHeader = false,
                        )
                    }
                    else -> sendSimpleResponse(output, 404, "Not Found", "Dropzone endpoint not available.")
                }
                return
            }

            // Strict session token gating — zero directory listing
            val expectedPrefix = "/s/$sessionToken"
            if (!path.startsWith(expectedPrefix)) {
                sendSimpleResponse(output, 403, "Forbidden", "Valid SHARE ANY session token required.")
                return
            }

            if (expiresAtMillis > 0L && System.currentTimeMillis() > expiresAtMillis) {
                sendSimpleResponse(output, 410, "Gone", "This transfer session has expired.")
                return
            }

            val providedPass = query["p"].orEmpty()
            if (sessionPasscodeHash.isNotBlank()) {
                val cookiePass = extractCookie(headers["cookie"].orEmpty(), "sa_pass")
                val okQuery = providedPass.isNotBlank() && FormatUtils.sha256String(providedPass) == sessionPasscodeHash
                val okCookie = cookiePass.isNotBlank() && cookiePass == sessionPasscodeHash
                if (!okQuery && !okCookie) {
                    val html = WebReceiverHtml.renderPasswordGate(
                        deviceName = deviceName,
                        token = sessionToken,
                        errorMsg = if (providedPass.isNotBlank()) "Incorrect passcode. Please try again." else "",
                    )
                    sendHtml(output, 401, "Unauthorized", html)
                    return
                }
            }

            registerPeer(peerLabel)
            val subPath = path.removePrefix(expectedPrefix)

            when {
                method == "GET" && (subPath.isEmpty() || subPath == "/") -> {
                    val snapshotFiles = synchronized(orderedIds) { orderedIds.mapNotNull { sharedFiles[it] } }
                        .map {
                            WebReceiverHtml.ManifestFile(
                                id = it.id,
                                name = it.name,
                                size = it.size,
                                mimeType = it.mimeType,
                                category = it.category.label,
                                sha256 = it.sha256,
                            )
                        }
                    val html = WebReceiverHtml.renderReceiverPage(
                        deviceName = deviceName,
                        token = sessionToken,
                        passcodeQuery = providedPass,
                        files = snapshotFiles,
                        clipboardText = clipboardText,
                        expiresAtMillis = expiresAtMillis,
                        downloadLimit = downloadLimit,
                        downloadsUsed = downloadsCounter.get(),
                        allowUpload = allowUpload,
                        transferNote = transferNote,
                        quickCode = quickCode,
                    )
                    val extraCookie = if (sessionPasscodeHash.isNotBlank()) {
                        "Set-Cookie: sa_pass=$sessionPasscodeHash; Path=/s/$sessionToken; SameSite=Lax\r\n"
                    } else ""
                    sendHtml(output, 200, "OK", html, extraCookie)
                }

                method == "GET" && subPath == "/manifest.json" -> {
                    val filesJson = synchronized(orderedIds) { orderedIds.mapNotNull { sharedFiles[it] } }
                        .joinToString(",") {
                            """{"id":"${escapeJson(it.id)}","name":"${escapeJson(it.name)}","size":${it.size},"mime":"${escapeJson(it.mimeType)}","sha256":"${escapeJson(it.sha256)}"}"""
                        }
                    sendJson(
                        output,
                        200,
                        """{"device":"${escapeJson(deviceName)}","note":"${escapeJson(transferNote)}","code":"${escapeJson(quickCode)}","files":[$filesJson],"clipboard":"${escapeJson(clipboardText)}","expiresAt":$expiresAtMillis}""",
                    )
                }

                method == "GET" && subPath.startsWith("/file/") -> {
                    val fileId = subPath.removePrefix("/file/").substringBefore('/')
                    val item = sharedFiles[fileId]
                    if (item == null) {
                        sendSimpleResponse(output, 404, "Not Found", "File not found in active session.")
                        return
                    }
                    if (downloadLimit > 0 && downloadsCounter.get() >= downloadLimit && headers["range"] == null) {
                        sendSimpleResponse(output, 403, "Forbidden", "Download limit reached for this session.")
                        return
                    }
                    streamFileDownload(socket, output, item, headers["range"], peerLabel, clientIp)
                }

                method == "GET" && subPath == "/clipboard" -> {
                    if (!lanClipboardSyncEnabled) {
                        sendSimpleResponse(output, 403, "Forbidden", "Universal clipboard sync is turned off.")
                        return
                    }
                    sendJson(output, 200, """{"text":"${escapeJson(clipboardText)}"}""")
                }

                method == "POST" && subPath == "/clipboard" -> {
                    if (!lanClipboardSyncEnabled) {
                        sendSimpleResponse(output, 403, "Forbidden", "Universal clipboard sync is turned off.")
                        return
                    }
                    val len = (headers["content-length"]?.toIntOrNull() ?: 0).coerceIn(0, 10_000)
                    val incoming = readFixedString(input, len).trim()
                    if (incoming.isBlank()) {
                        sendSimpleResponse(output, 400, "Bad Request", "Empty clipboard text.")
                        return
                    }
                    clipboardText = incoming
                    onClipboardReceived?.invoke(incoming, peerLabel)
                    sendJson(output, 200, """{"ok":true}""")
                }

                method == "POST" && subPath == "/upload" -> {
                    if (!allowUpload) {
                        sendSimpleResponse(output, 403, "Forbidden", "Browser uploads are disabled for this session.")
                        return
                    }
                    val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L
                    val rawName = query["name"] ?: "received_${System.currentTimeMillis()}"
                    val senderToken = headers["authorization"].orEmpty().removePrefix("Bearer ").trim()
                    val isPaired = senderToken.isNotBlank() && onRemoteAuthorized?.invoke(FormatUtils.sha256String(senderToken)) != null
                    receiveBrowserUpload(
                        socket = socket,
                        input = input,
                        output = output,
                        rawName = rawName,
                        contentLength = contentLength,
                        peerLabel = peerLabel,
                        clientIp = clientIp,
                        sourceRoute = "SESSION",
                        isTrustedHeader = isPaired,
                    )
                }

                else -> sendSimpleResponse(output, 404, "Not Found", "Endpoint not available.")
            }
        } catch (_: Exception) {
            // Client disconnected or aborted transfer gracefully
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun streamFileDownload(
        socket: Socket,
        output: OutputStream,
        item: SharedFileItem,
        rangeHeader: String?,
        peerLabel: String,
        clientIp: String,
    ) {
        val total = item.size
        var start = 0L
        var end = if (total > 0L) total - 1L else -1L
        var partial = false

        if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=") && total > 0L) {
            val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            val dash = spec.indexOf('-')
            if (dash >= 0) {
                val sStr = spec.substring(0, dash).trim()
                val eStr = spec.substring(dash + 1).trim()
                if (sStr.isNotEmpty()) {
                    start = sStr.toLongOrNull()?.coerceIn(0L, total - 1L) ?: 0L
                    end = eStr.toLongOrNull()?.coerceIn(start, total - 1L) ?: (total - 1L)
                    partial = true
                }
            }
        }

        val length = if (total > 0L) (end - start + 1L).coerceAtLeast(0L) else -1L
        val slots = transferSlots
        val acquired = runCatching { slots.tryAcquire(10, TimeUnit.SECONDS) }.getOrDefault(false)
        if (!acquired) {
            sendSimpleResponse(output, 503, "Service Unavailable", "Transfer queue busy (max $maxConcurrentTransfers active). Retry shortly.")
            return
        }
        val txId = "out_${item.id}_${System.nanoTime()}"
        activeSockets[txId] = socket

        val progress = PeerTransferProgress(
            id = txId,
            fileId = item.id,
            fileName = item.name,
            peerAddress = clientIp,
            peerLabel = peerLabel,
            direction = "OUT",
            totalBytes = total,
            bytesTransferred = start,
            speedBytesPerSec = 0.0,
            status = "Transferring",
            sha256 = item.sha256,
        )
        upsertTransfer(progress)

        val safeName = item.name.replace("\"", "_")
        val header = buildString {
            append(if (partial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
            append("Content-Type: ${item.mimeType}\r\n")
            append("Content-Disposition: attachment; filename=\"$safeName\"\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (item.sha256.isNotBlank()) append("X-SHA256: ${item.sha256}\r\n")
            if (partial && total > 0L) append("Content-Range: bytes $start-$end/$total\r\n")
            if (length >= 0L) append("Content-Length: $length\r\n")
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.ISO_8859_1))

        val buffer = ByteArray(64 * 1024)
        var sent = 0L
        var lastTick = System.currentTimeMillis()
        val startMs = lastTick
        var peakSpeed = 0.0

        try {
            val stream = context.contentResolver.openInputStream(item.uri)
                ?: throw IllegalStateException("Cannot open file stream.")
            stream.use { input ->
                if (start > 0L) {
                    var toSkip = start
                    while (toSkip > 0L) {
                        val skipped = input.skip(toSkip)
                        if (skipped <= 0L) break
                        toSkip -= skipped
                    }
                }
                while (runningFlag.get()) {
                    val maxRead = if (length >= 0L) minOf(buffer.size.toLong(), length - sent).toInt() else buffer.size
                    if (maxRead <= 0) break
                    val read = input.read(buffer, 0, maxRead)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    sent += read
                    throttleIfNeeded(sent, startMs)
                    val now = System.currentTimeMillis()
                    if (now - lastTick >= 200L) {
                        val elapsed = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                        val curSpeed = sent / elapsed
                        if (curSpeed > peakSpeed) peakSpeed = curSpeed
                        updateTransfer(txId) {
                            it.copy(
                                bytesTransferred = start + sent,
                                speedBytesPerSec = curSpeed,
                                peakSpeedBytesPerSec = peakSpeed,
                                durationMillis = now - startMs,
                                updatedAtMillis = now,
                            )
                        }
                        lastTick = now
                    }
                }
                output.flush()
            }
            val finalUsed = if (!partial || start == 0L) downloadsCounter.incrementAndGet() else downloadsCounter.get()
            _state.update { it.copy(downloadsUsed = finalUsed) }
            val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val avgSpeed = sent / (durationMs / 1000.0)
            val done = progress.copy(
                bytesTransferred = start + sent,
                speedBytesPerSec = avgSpeed,
                peakSpeedBytesPerSec = maxOf(peakSpeed, avgSpeed),
                durationMillis = durationMs,
                status = "Completed",
                updatedAtMillis = System.currentTimeMillis(),
            )
            upsertTransfer(done)
            onDownloadCompleted?.invoke(done)
        } catch (_: Exception) {
            updateTransfer(txId) {
                if (it.status == "Cancelled") it else it.copy(status = "Failed", speedBytesPerSec = 0.0)
            }
        } finally {
            activeSockets.remove(txId)
            slots.release()
        }
    }

    private fun receiveBrowserUpload(
        socket: Socket,
        input: InputStream,
        output: OutputStream,
        rawName: String,
        contentLength: Long,
        peerLabel: String,
        clientIp: String,
        sourceRoute: String = "SESSION",
        isTrustedHeader: Boolean = false,
    ) {
        val cleanName = FormatUtils.sanitizeFileName(URLDecoder.decode(rawName, "UTF-8"))
        val detectedCat = FormatUtils.detectCategory(cleanName, null)

        if (sourceRoute == "DROPZONE") {
            val maxBytes = dropzoneMaxSizeMb * 1024L * 1024L
            if (contentLength > maxBytes) {
                sendSimpleResponse(output, 413, "Payload Too Large", "Dropzone limit is ${dropzoneMaxSizeMb} MB per file.")
                return
            }
            if (dropzoneAllowedCategories.isNotEmpty() && detectedCat.name !in dropzoneAllowedCategories && detectedCat.label !in dropzoneAllowedCategories) {
                sendSimpleResponse(output, 415, "Unsupported Media Type", "File category ${detectedCat.label} is not allowed in this Dropzone.")
                return
            }
        }

        val storage = NetworkDiagnostics.checkStorage(context)
        if (contentLength > 0L && !storage.sufficientFor(contentLength)) {
            sendSimpleResponse(
                output,
                507,
                "Insufficient Storage",
                "Not enough free storage on receiver (${FormatUtils.formatBytes(storage.freeBytes)} free).",
            )
            return
        }
        val slots = transferSlots
        val acquired = runCatching { slots.tryAcquire(10, TimeUnit.SECONDS) }.getOrDefault(false)
        if (!acquired) {
            sendSimpleResponse(output, 503, "Service Unavailable", "Transfer queue busy (max $maxConcurrentTransfers active). Retry shortly.")
            return
        }

        val nameTrusted = trustedLabels.any { t -> t.isNotBlank() && peerLabel.lowercase().contains(t) }
        val senderTrusted = isTrustedHeader || nameTrusted
        val autoAccept = sourceRoute != "DROPZONE" && TransferTelemetryAnalyzer.shouldAutoAccept(approvalRule, senderTrusted)

        val targetDir = if (autoAccept) {
            val baseDir = getDownloadsDirectory(context)
            if (autoOrganizeReceived) NetworkDiagnostics.organizedSubfolderFor(baseDir, detectedCat) else baseDir
        } else {
            getQuarantineDirectory(context)
        }
        val outFile = uniqueTargetFile(targetDir, cleanName)
        val txId = "in_${System.nanoTime()}"
        activeSockets[txId] = socket

        val progress = PeerTransferProgress(
            id = txId,
            fileId = txId,
            fileName = outFile.name,
            peerAddress = clientIp,
            peerLabel = peerLabel,
            direction = "IN",
            totalBytes = contentLength.coerceAtLeast(0L),
            bytesTransferred = 0L,
            speedBytesPerSec = 0.0,
            status = "Transferring",
            localPath = outFile.absolutePath,
        )
        upsertTransfer(progress)

        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        var received = 0L
        val startMs = System.currentTimeMillis()
        var lastTick = startMs
        var peakSpeed = 0.0

        try {
            FileOutputStream(outFile).use { fos ->
                while (runningFlag.get() && (contentLength <= 0L || received < contentLength)) {
                    val toRead = if (contentLength > 0L) minOf(buffer.size.toLong(), contentLength - received).toInt() else buffer.size
                    val read = input.read(buffer, 0, toRead)
                    if (read <= 0) break
                    if (sourceRoute == "DROPZONE" && (received + read) > dropzoneMaxSizeMb * 1024L * 1024L) {
                        error("File exceeded Dropzone size limit.")
                    }
                    fos.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                    received += read
                    throttleIfNeeded(received, startMs)
                    val now = System.currentTimeMillis()
                    if (now - lastTick >= 200L) {
                        val elapsed = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                        val curSpeed = received / elapsed
                        if (curSpeed > peakSpeed) peakSpeed = curSpeed
                        updateTransfer(txId) {
                            it.copy(
                                bytesTransferred = received,
                                speedBytesPerSec = curSpeed,
                                peakSpeedBytesPerSec = peakSpeed,
                                durationMillis = now - startMs,
                                updatedAtMillis = now,
                            )
                        }
                        lastTick = now
                    }
                }
            }
            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            val durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val avgSpeed = received / (durationMs / 1000.0)
            val done = progress.copy(
                totalBytes = received,
                bytesTransferred = received,
                speedBytesPerSec = avgSpeed,
                peakSpeedBytesPerSec = maxOf(peakSpeed, avgSpeed),
                durationMillis = durationMs,
                status = if (autoAccept) "Completed" else "Pending approval",
                sha256 = hex,
                localPath = outFile.absolutePath,
                updatedAtMillis = System.currentTimeMillis(),
            )
            upsertTransfer(done)
            if (autoAccept) {
                onUploadCompleted?.invoke(done)
            } else {
                onInboxPending?.invoke(
                    InboxItem(
                        id = "inb_${FormatUtils.generateShortCode(8)}",
                        fileName = outFile.name,
                        fileSize = received,
                        mimeType = "application/octet-stream",
                        category = detectedCat.name,
                        senderLabel = peerLabel,
                        senderTrusted = senderTrusted,
                        sourceRoute = sourceRoute,
                        sha256 = hex,
                        quarantinePath = outFile.absolutePath,
                        receivedAtMillis = System.currentTimeMillis(),
                        status = "Pending",
                    ),
                )
            }
            sendJson(
                output,
                200,
                """{"ok":true,"name":"${escapeJson(outFile.name)}","size":$received,"sha256":"$hex","quarantined":${!autoAccept}}""",
            )
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            updateTransfer(txId) { it.copy(status = "Failed", speedBytesPerSec = 0.0) }
            sendSimpleResponse(output, 500, "Server Error", "Upload interrupted: ${e.message ?: "error"}")
        } finally {
            activeSockets.remove(txId)
            slots.release()
        }
    }

    private fun throttleIfNeeded(bytesMoved: Long, startMs: Long) {
        val limitKbps = bandwidthLimitKbps
        if (limitKbps <= 0) return
        val bytesPerSec = limitKbps * 1024.0
        val expectedMs = (bytesMoved / bytesPerSec * 1000.0).toLong()
        val elapsedMs = System.currentTimeMillis() - startMs
        val sleepMs = expectedMs - elapsedMs
        if (sleepMs > 0L) {
            runCatching { Thread.sleep(sleepMs.coerceAtMost(1_000L)) }
        }
    }

    private fun registerPeer(label: String) {
        if (connectedPeerSet.add(label)) {
            _state.update { it.copy(connectedPeers = connectedPeerSet.toList()) }
        }
    }

    private fun upsertTransfer(tx: PeerTransferProgress) {
        _state.update { snap ->
            val updated = snap.activeTransfers.toMutableList()
            val idx = updated.indexOfFirst { it.id == tx.id }
            if (idx >= 0) updated[idx] = tx else updated.add(0, tx)
            snap.copy(activeTransfers = updated.take(30))
        }
    }

    private fun updateTransfer(id: String, transform: (PeerTransferProgress) -> PeerTransferProgress) {
        _state.update { snap ->
            snap.copy(
                activeTransfers = snap.activeTransfers.map { if (it.id == id) transform(it) else it },
            )
        }
    }

    private fun readAsciiLine(input: InputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) return if (baos.size() == 0) null else baos.toString("ISO_8859_1")
            if (b == '\n'.code) {
                val str = baos.toString("ISO_8859_1")
                return if (prev == '\r'.code) str.dropLast(1) else str
            }
            if (baos.size() > 8192) return null
            baos.write(b)
            prev = b
        }
    }

    private fun readFixedString(input: InputStream, length: Int): String {
        if (length <= 0) return ""
        val buf = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val r = input.read(buf, offset, length - offset)
            if (r <= 0) break
            offset += r
        }
        return String(buf, 0, offset, Charsets.UTF_8)
    }

    private fun parseQuery(q: String): Map<String, String> {
        if (q.isBlank()) return emptyMap()
        return q.split('&').mapNotNull { pair ->
            val eq = pair.indexOf('=')
            if (eq <= 0) null
            else runCatching {
                URLDecoder.decode(pair.substring(0, eq), "UTF-8") to URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
            }.getOrNull()
        }.toMap()
    }

    private fun extractCookie(cookieHeader: String, key: String): String =
        cookieHeader.split(';').map { it.trim() }
            .firstOrNull { it.startsWith("$key=") }
            ?.substringAfter('=')
            .orEmpty()

    private fun parsePeerLabel(ua: String, ip: String): String {
        val low = ua.lowercase()
        val os = when {
            "iphone" in low -> "iPhone"
            "ipad" in low -> "iPad"
            "android" in low -> "Android"
            "windows" in low -> "Windows PC"
            "macintosh" in low || "mac os" in low -> "Mac"
            "linux" in low -> "Linux"
            else -> "Browser"
        }
        return "$os ($ip)"
    }

    private fun sendHtml(out: OutputStream, code: Int, reason: String, body: String, extraHeaders: String = "") {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n${extraHeaders}Connection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun sendJson(out: OutputStream, code: Int, body: String) {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun sendSimpleResponse(out: OutputStream, code: Int, reason: String, message: String) {
        val bytes = message.toByteArray(Charsets.UTF_8)
        val header = "HTTP/1.1 $code $reason\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        out.write(header.toByteArray(Charsets.ISO_8859_1))
        out.write(bytes)
        out.flush()
    }

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "")

    companion object {
        fun getDownloadsDirectory(context: Context): File {
            val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            return File(base, "ShareAny").apply { mkdirs() }
        }

        fun getQuarantineDirectory(context: Context): File =
            File(context.filesDir, "inbox_quarantine").apply { mkdirs() }

        fun uniqueTargetFile(dir: File, name: String): File {
            var candidate = File(dir, name)
            if (!candidate.exists()) return candidate
            val stem = name.substringBeforeLast('.', name)
            val ext = name.substringAfterLast('.', "")
            var idx = 1
            while (candidate.exists() && idx < 999) {
                val next = if (ext.isNotEmpty() && ext != name) "${stem}_$idx.$ext" else "${stem}_$idx"
                candidate = File(dir, next)
                idx++
            }
            return candidate
        }

        suspend fun computeItemSha256(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { FormatUtils.computeStreamSha256(it) }.orEmpty()
            }.getOrDefault("")
        }
    }
}
