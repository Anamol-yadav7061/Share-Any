package com.example.data

import android.content.Context
import com.example.core.FormatUtils
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

data class ScheduledTransfer(
    val id: String,
    val title: String,
    val fileCount: Int,
    val fileUris: List<String>,
    val mode: String, // "OFFLINE" | "ONLINE"
    val note: String,
    val scheduledAtMillis: Long,
    val expiryMinutes: Int,
    val downloadLimit: Int,
    val passcode: String,
    val status: String = "Scheduled", // "Scheduled" | "Started" | "Cancelled"
)

data class DiagnosticLogEntry(
    val id: String,
    val timestampMillis: Long,
    val level: String, // "INFO" | "WARN" | "ERROR"
    val message: String,
)

data class InboxItem(
    val id: String,
    val fileName: String,
    val fileSize: Long,
    val mimeType: String,
    val category: String,
    val senderLabel: String,
    val senderTrusted: Boolean,
    val sourceRoute: String, // "SESSION" | "DROPZONE"
    val sha256: String,
    val quarantinePath: String,
    val receivedAtMillis: Long,
    val status: String = "Pending", // "Pending" | "Approved" | "Rejected"
)

data class PairedDeviceGrant(
    val id: String,
    val deviceName: String,
    val tokenHash: String,
    val remoteControlGranted: Boolean,
    val createdAtMillis: Long,
    val lastUsedAtMillis: Long = 0L,
)

data class WatchFolderRule(
    val id: String,
    val treeUri: String,
    val label: String,
    val autoTransfer: Boolean = false,
    val lastScanMillis: Long = 0L,
    val seenSignatures: Set<String> = emptySet(),
)

data class FavoriteDeviceEntry(
    val id: String,
    val name: String,
    val platform: String,
    val addedAtMillis: Long,
)

data class AppNotificationItem(
    val id: String,
    val title: String,
    val body: String,
    val category: String, // "TRANSFER" | "INBOX" | "PAIRING" | "SYSTEM" | "ERROR"
    val timestampMillis: Long,
    val read: Boolean = false,
)

/**
 * Pure device-local store backing Guest Mode (no sign-in / no backend account required)
 * plus scheduled transfers and diagnostics logs. Never calls Firebase or uploads anything.
 */
class LocalGuestStore(context: Context) {
    private val storeFile = File(context.applicationContext.filesDir, "share_any_guest_store.json")
    private val lock = Any()

    private val _transfers = MutableStateFlow<List<TransferRecord>>(emptyList())
    val transfers: StateFlow<List<TransferRecord>> = _transfers.asStateFlow()

    private val _clips = MutableStateFlow<List<ClipboardItem>>(emptyList())
    val clips: StateFlow<List<ClipboardItem>> = _clips.asStateFlow()

    private val _shares = MutableStateFlow<List<OnlineShareSession>>(emptyList())
    val shares: StateFlow<List<OnlineShareSession>> = _shares.asStateFlow()

    private val _scheduled = MutableStateFlow<List<ScheduledTransfer>>(emptyList())
    val scheduled: StateFlow<List<ScheduledTransfer>> = _scheduled.asStateFlow()

    private val _logs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val logs: StateFlow<List<DiagnosticLogEntry>> = _logs.asStateFlow()

    private val _inbox = MutableStateFlow<List<InboxItem>>(emptyList())
    val inboxItems: StateFlow<List<InboxItem>> = _inbox.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<PairedDeviceGrant>>(emptyList())
    val pairedDevices: StateFlow<List<PairedDeviceGrant>> = _pairedDevices.asStateFlow()

    private val _watchFolders = MutableStateFlow<List<WatchFolderRule>>(emptyList())
    val watchFolders: StateFlow<List<WatchFolderRule>> = _watchFolders.asStateFlow()

    private val _favoriteDevices = MutableStateFlow<List<FavoriteDeviceEntry>>(emptyList())
    val favoriteDevices: StateFlow<List<FavoriteDeviceEntry>> = _favoriteDevices.asStateFlow()

    private val _notifications = MutableStateFlow<List<AppNotificationItem>>(emptyList())
    val notifications: StateFlow<List<AppNotificationItem>> = _notifications.asStateFlow()

    init {
        loadFromDisk()
    }

    fun appendLog(level: String, message: String) {
        val entry = DiagnosticLogEntry(
            id = FormatUtils.generateShortCode(8),
            timestampMillis = System.currentTimeMillis(),
            level = level,
            message = message.take(260),
        )
        _logs.value = (listOf(entry) + _logs.value).take(80)
        if (level == "ERROR" || level == "WARN" || message.startsWith("Sent ") || message.startsWith("Received ") || message.startsWith("Paired ") || message.contains("Inbox")) {
            val cat = when {
                level == "ERROR" -> "ERROR"
                message.contains("Paired", ignoreCase = true) || message.contains("Pairing", ignoreCase = true) -> "PAIRING"
                message.contains("Inbox", ignoreCase = true) || message.contains("Dropzone", ignoreCase = true) -> "INBOX"
                message.startsWith("Sent ") || message.startsWith("Received ") -> "TRANSFER"
                else -> "SYSTEM"
            }
            pushNotification(
                title = when (cat) {
                    "TRANSFER" -> "Transfer Update"
                    "INBOX" -> "Shared Inbox"
                    "PAIRING" -> "Device Pairing"
                    "ERROR" -> "Transfer Alert"
                    else -> "System Event"
                },
                body = message.take(180),
                category = cat,
            )
        }
    }

    fun pushNotification(title: String, body: String, category: String = "SYSTEM") {
        val item = AppNotificationItem(
            id = "n_${System.currentTimeMillis()}_${FormatUtils.generateShortCode(4)}",
            title = title.take(80),
            body = body.take(200),
            category = category,
            timestampMillis = System.currentTimeMillis(),
            read = false,
        )
        _notifications.value = (listOf(item) + _notifications.value).take(60)
    }

    fun markAllNotificationsRead() {
        _notifications.value = _notifications.value.map { it.copy(read = true) }
    }

    fun clearNotifications() {
        _notifications.value = emptyList()
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    suspend fun addTransfer(record: TransferRecord): String = withContext(Dispatchers.IO) {
        val id = record.id.ifBlank { "loc_${System.currentTimeMillis()}_${FormatUtils.generateShortCode(4)}" }
        val saved = record.copy(
            id = id,
            createdAt = record.createdAt ?: Timestamp(Date()),
        )
        synchronized(lock) {
            _transfers.value = (listOf(saved) + _transfers.value).take(150)
            persistLocked()
        }
        id
    }

    suspend fun toggleTransferFavorite(id: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _transfers.value = _transfers.value.map { if (it.id == id) it.copy(favorite = favorite) else it }
            persistLocked()
        }
    }

    suspend fun deleteTransfer(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _transfers.value = _transfers.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun addClip(title: String, content: String, kind: ClipboardKind): String = withContext(Dispatchers.IO) {
        val id = "clip_${System.currentTimeMillis()}_${FormatUtils.generateShortCode(4)}"
        val item = ClipboardItem(
            id = id,
            title = title.trim().take(120),
            content = content.trim().take(10_000),
            kind = kind.name,
            favorite = false,
            createdAt = Timestamp(Date()),
        )
        synchronized(lock) {
            _clips.value = (listOf(item) + _clips.value).take(100)
            persistLocked()
        }
        id
    }

    suspend fun toggleClipFavorite(id: String, favorite: Boolean) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _clips.value = _clips.value.map { if (it.id == id) it.copy(favorite = favorite) else it }
            persistLocked()
        }
    }

    suspend fun deleteClip(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _clips.value = _clips.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun addShareSession(session: OnlineShareSession): String = withContext(Dispatchers.IO) {
        val id = session.id.ifBlank { "sh_${System.currentTimeMillis()}_${FormatUtils.generateShortCode(4)}" }
        val saved = session.copy(id = id, createdAt = session.createdAt ?: Timestamp(Date()))
        synchronized(lock) {
            _shares.value = (listOf(saved) + _shares.value).take(60)
            persistLocked()
        }
        id
    }

    suspend fun deactivateShare(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _shares.value = _shares.value.map { if (it.id == id) it.copy(active = false) else it }
            persistLocked()
        }
    }

    suspend fun addScheduled(item: ScheduledTransfer) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _scheduled.value = (listOf(item) + _scheduled.value).take(40)
            persistLocked()
        }
    }

    suspend fun updateScheduledStatus(id: String, status: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _scheduled.value = _scheduled.value.map { if (it.id == id) it.copy(status = status) else it }
            persistLocked()
        }
    }

    suspend fun deleteScheduled(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _scheduled.value = _scheduled.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun addInboxItem(item: InboxItem) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _inbox.value = (listOf(item) + _inbox.value).take(100)
            persistLocked()
        }
    }

    suspend fun updateInboxStatus(id: String, status: String, newPath: String? = null) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _inbox.value = _inbox.value.map {
                if (it.id == id) it.copy(status = status, quarantinePath = newPath ?: it.quarantinePath) else it
            }
            persistLocked()
        }
    }

    suspend fun deleteInboxItem(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _inbox.value = _inbox.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun addPairedDevice(grant: PairedDeviceGrant) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _pairedDevices.value = (listOf(grant) + _pairedDevices.value.filterNot { it.id == grant.id }).take(30)
            persistLocked()
        }
    }

    suspend fun updatePairedRemotePermission(id: String, granted: Boolean) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _pairedDevices.value = _pairedDevices.value.map {
                if (it.id == id) it.copy(remoteControlGranted = granted) else it
            }
            persistLocked()
        }
    }

    suspend fun touchPairedDevice(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val now = System.currentTimeMillis()
            _pairedDevices.value = _pairedDevices.value.map {
                if (it.id == id) it.copy(lastUsedAtMillis = now) else it
            }
            persistLocked()
        }
    }

    suspend fun revokePairedDevice(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _pairedDevices.value = _pairedDevices.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun revokeAllPairedDevices() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _pairedDevices.value = emptyList()
            persistLocked()
        }
    }

    suspend fun upsertWatchFolder(rule: WatchFolderRule) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _watchFolders.value = (listOf(rule) + _watchFolders.value.filterNot { it.id == rule.id }).take(10)
            persistLocked()
        }
    }

    suspend fun removeWatchFolder(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _watchFolders.value = _watchFolders.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun toggleFavoriteDevice(id: String, name: String, platform: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            val exists = _favoriteDevices.value.any { it.id == id }
            _favoriteDevices.value = if (exists) {
                _favoriteDevices.value.filterNot { it.id == id }
            } else {
                (listOf(FavoriteDeviceEntry(id, name.take(64), platform.take(32), System.currentTimeMillis())) + _favoriteDevices.value).take(30)
            }
            persistLocked()
        }
    }

    suspend fun removeFavoriteDevice(id: String) = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _favoriteDevices.value = _favoriteDevices.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun clearAllGuestHistory() = withContext(Dispatchers.IO) {
        synchronized(lock) {
            _transfers.value = emptyList()
            _clips.value = emptyList()
            _shares.value = emptyList()
            _scheduled.value = emptyList()
            _inbox.value = _inbox.value.filter { it.status == "Pending" }
            persistLocked()
        }
    }

    private fun loadFromDisk() {
        synchronized(lock) {
            if (!storeFile.exists()) return
            runCatching {
                val root = JSONObject(storeFile.readText(Charsets.UTF_8))
                val txArr = root.optJSONArray("transfers") ?: JSONArray()
                _transfers.value = buildList {
                    for (i in 0 until txArr.length()) {
                        val o = txArr.getJSONObject(i)
                        val ms = o.optLong("createdAtMillis", 0L)
                        add(
                            TransferRecord(
                                id = o.optString("id"),
                                fileName = o.optString("fileName"),
                                fileSize = o.optLong("fileSize"),
                                mimeType = o.optString("mimeType", "application/octet-stream"),
                                category = o.optString("category", FileCategory.OTHER.name),
                                mode = o.optString("mode", TransferMode.OFFLINE_HTTP.name),
                                direction = o.optString("direction", TransferDirection.SENT.name),
                                status = o.optString("status", TransferStatus.COMPLETED.name),
                                sha256 = o.optString("sha256"),
                                peerDeviceName = o.optString("peerDeviceName"),
                                shareUrl = o.optString("shareUrl"),
                                localPath = o.optString("localPath"),
                                errorMessage = o.optString("errorMessage"),
                                expiresAtMillis = o.optLong("expiresAtMillis"),
                                downloadCount = o.optLong("downloadCount"),
                                downloadLimit = o.optLong("downloadLimit"),
                                passwordProtected = o.optBoolean("passwordProtected"),
                                favorite = o.optBoolean("favorite"),
                                durationMillis = o.optLong("durationMillis", 0L),
                                avgSpeedBytesPerSec = o.optDouble("avgSpeedBytesPerSec", 0.0),
                                peakSpeedBytesPerSec = o.optDouble("peakSpeedBytesPerSec", 0.0),
                                transportLabel = o.optString("transportLabel"),
                                createdAt = if (ms > 0L) Timestamp(Date(ms)) else null,
                            ),
                        )
                    }
                }
                val clipArr = root.optJSONArray("clips") ?: JSONArray()
                _clips.value = buildList {
                    for (i in 0 until clipArr.length()) {
                        val o = clipArr.getJSONObject(i)
                        val ms = o.optLong("createdAtMillis", 0L)
                        add(
                            ClipboardItem(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                content = o.optString("content"),
                                kind = o.optString("kind", ClipboardKind.TEXT.name),
                                favorite = o.optBoolean("favorite"),
                                createdAt = if (ms > 0L) Timestamp(Date(ms)) else null,
                            ),
                        )
                    }
                }
                val shArr = root.optJSONArray("shares") ?: JSONArray()
                _shares.value = buildList {
                    for (i in 0 until shArr.length()) {
                        val o = shArr.getJSONObject(i)
                        val ms = o.optLong("createdAtMillis", 0L)
                        add(
                            OnlineShareSession(
                                id = o.optString("id"),
                                shareCode = o.optString("shareCode"),
                                summaryName = o.optString("summaryName"),
                                totalSize = o.optLong("totalSize"),
                                itemCount = o.optLong("itemCount", 1L),
                                expiresAtMillis = o.optLong("expiresAtMillis"),
                                downloadLimit = o.optLong("downloadLimit"),
                                downloadCount = o.optLong("downloadCount"),
                                passwordProtected = o.optBoolean("passwordProtected"),
                                shareUrl = o.optString("shareUrl"),
                                sha256Summary = o.optString("sha256Summary"),
                                storageMode = o.optString("storageMode", "LOCAL_LAN"),
                                note = o.optString("note"),
                                active = o.optBoolean("active", true),
                                createdAt = if (ms > 0L) Timestamp(Date(ms)) else null,
                            ),
                        )
                    }
                }
                val scArr = root.optJSONArray("scheduled") ?: JSONArray()
                _scheduled.value = buildList {
                    for (i in 0 until scArr.length()) {
                        val o = scArr.getJSONObject(i)
                        val uArr = o.optJSONArray("fileUris") ?: JSONArray()
                        val uris = (0 until uArr.length()).map { uArr.getString(it) }
                        add(
                            ScheduledTransfer(
                                id = o.optString("id"),
                                title = o.optString("title"),
                                fileCount = o.optInt("fileCount"),
                                fileUris = uris,
                                mode = o.optString("mode", "OFFLINE"),
                                note = o.optString("note"),
                                scheduledAtMillis = o.optLong("scheduledAtMillis"),
                                expiryMinutes = o.optInt("expiryMinutes", 60),
                                downloadLimit = o.optInt("downloadLimit", 10),
                                passcode = o.optString("passcode"),
                                status = o.optString("status", "Scheduled"),
                            ),
                        )
                    }
                }
                val inArr = root.optJSONArray("inbox") ?: JSONArray()
                _inbox.value = buildList {
                    for (i in 0 until inArr.length()) {
                        val o = inArr.getJSONObject(i)
                        add(
                            InboxItem(
                                id = o.optString("id"),
                                fileName = o.optString("fileName"),
                                fileSize = o.optLong("fileSize"),
                                mimeType = o.optString("mimeType", "application/octet-stream"),
                                category = o.optString("category", FileCategory.OTHER.name),
                                senderLabel = o.optString("senderLabel"),
                                senderTrusted = o.optBoolean("senderTrusted"),
                                sourceRoute = o.optString("sourceRoute", "SESSION"),
                                sha256 = o.optString("sha256"),
                                quarantinePath = o.optString("quarantinePath"),
                                receivedAtMillis = o.optLong("receivedAtMillis"),
                                status = o.optString("status", "Pending"),
                            ),
                        )
                    }
                }
                val pairArr = root.optJSONArray("paired") ?: JSONArray()
                _pairedDevices.value = buildList {
                    for (i in 0 until pairArr.length()) {
                        val o = pairArr.getJSONObject(i)
                        add(
                            PairedDeviceGrant(
                                id = o.optString("id"),
                                deviceName = o.optString("deviceName"),
                                tokenHash = o.optString("tokenHash"),
                                remoteControlGranted = o.optBoolean("remoteControlGranted"),
                                createdAtMillis = o.optLong("createdAtMillis"),
                                lastUsedAtMillis = o.optLong("lastUsedAtMillis"),
                            ),
                        )
                    }
                }
                val wfArr = root.optJSONArray("watchFolders") ?: JSONArray()
                _watchFolders.value = buildList {
                    for (i in 0 until wfArr.length()) {
                        val o = wfArr.getJSONObject(i)
                        val sArr = o.optJSONArray("seenSignatures") ?: JSONArray()
                        val seen = (0 until sArr.length()).map { sArr.getString(it) }.toSet()
                        add(
                            WatchFolderRule(
                                id = o.optString("id"),
                                treeUri = o.optString("treeUri"),
                                label = o.optString("label"),
                                autoTransfer = o.optBoolean("autoTransfer"),
                                lastScanMillis = o.optLong("lastScanMillis"),
                                seenSignatures = seen,
                            ),
                        )
                    }
                }
                val favDevArr = root.optJSONArray("favoriteDevices") ?: JSONArray()
                _favoriteDevices.value = buildList {
                    for (i in 0 until favDevArr.length()) {
                        val o = favDevArr.getJSONObject(i)
                        add(
                            FavoriteDeviceEntry(
                                id = o.optString("id"),
                                name = o.optString("name"),
                                platform = o.optString("platform"),
                                addedAtMillis = o.optLong("addedAtMillis"),
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun persistLocked() {
        runCatching {
            val root = JSONObject()
            root.put(
                "transfers",
                JSONArray().apply {
                    _transfers.value.forEach { t ->
                        put(
                            JSONObject().apply {
                                put("id", t.id)
                                put("fileName", t.fileName)
                                put("fileSize", t.fileSize)
                                put("mimeType", t.mimeType)
                                put("category", t.category)
                                put("mode", t.mode)
                                put("direction", t.direction)
                                put("status", t.status)
                                put("sha256", t.sha256)
                                put("peerDeviceName", t.peerDeviceName)
                                put("shareUrl", t.shareUrl)
                                put("localPath", t.localPath)
                                put("errorMessage", t.errorMessage)
                                put("expiresAtMillis", t.expiresAtMillis)
                                put("downloadCount", t.downloadCount)
                                put("downloadLimit", t.downloadLimit)
                                put("passwordProtected", t.passwordProtected)
                                put("favorite", t.favorite)
                                put("durationMillis", t.durationMillis)
                                put("avgSpeedBytesPerSec", t.avgSpeedBytesPerSec)
                                put("peakSpeedBytesPerSec", t.peakSpeedBytesPerSec)
                                put("transportLabel", t.transportLabel)
                                put("createdAtMillis", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            },
                        )
                    }
                },
            )
            root.put(
                "clips",
                JSONArray().apply {
                    _clips.value.forEach { c ->
                        put(
                            JSONObject().apply {
                                put("id", c.id)
                                put("title", c.title)
                                put("content", c.content)
                                put("kind", c.kind)
                                put("favorite", c.favorite)
                                put("createdAtMillis", c.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            },
                        )
                    }
                },
            )
            root.put(
                "shares",
                JSONArray().apply {
                    _shares.value.forEach { s ->
                        put(
                            JSONObject().apply {
                                put("id", s.id)
                                put("shareCode", s.shareCode)
                                put("summaryName", s.summaryName)
                                put("totalSize", s.totalSize)
                                put("itemCount", s.itemCount)
                                put("expiresAtMillis", s.expiresAtMillis)
                                put("downloadLimit", s.downloadLimit)
                                put("downloadCount", s.downloadCount)
                                put("passwordProtected", s.passwordProtected)
                                put("shareUrl", s.shareUrl)
                                put("sha256Summary", s.sha256Summary)
                                put("storageMode", s.storageMode)
                                put("note", s.note)
                                put("active", s.active)
                                put("createdAtMillis", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                            },
                        )
                    }
                },
            )
            root.put(
                "scheduled",
                JSONArray().apply {
                    _scheduled.value.forEach { sc ->
                        put(
                            JSONObject().apply {
                                put("id", sc.id)
                                put("title", sc.title)
                                put("fileCount", sc.fileCount)
                                put("fileUris", JSONArray(sc.fileUris))
                                put("mode", sc.mode)
                                put("note", sc.note)
                                put("scheduledAtMillis", sc.scheduledAtMillis)
                                put("expiryMinutes", sc.expiryMinutes)
                                put("downloadLimit", sc.downloadLimit)
                                put("passcode", sc.passcode)
                                put("status", sc.status)
                            },
                        )
                    }
                },
            )
            root.put(
                "inbox",
                JSONArray().apply {
                    _inbox.value.forEach { item ->
                        put(
                            JSONObject().apply {
                                put("id", item.id)
                                put("fileName", item.fileName)
                                put("fileSize", item.fileSize)
                                put("mimeType", item.mimeType)
                                put("category", item.category)
                                put("senderLabel", item.senderLabel)
                                put("senderTrusted", item.senderTrusted)
                                put("sourceRoute", item.sourceRoute)
                                put("sha256", item.sha256)
                                put("quarantinePath", item.quarantinePath)
                                put("receivedAtMillis", item.receivedAtMillis)
                                put("status", item.status)
                            },
                        )
                    }
                },
            )
            root.put(
                "paired",
                JSONArray().apply {
                    _pairedDevices.value.forEach { p ->
                        put(
                            JSONObject().apply {
                                put("id", p.id)
                                put("deviceName", p.deviceName)
                                put("tokenHash", p.tokenHash)
                                put("remoteControlGranted", p.remoteControlGranted)
                                put("createdAtMillis", p.createdAtMillis)
                                put("lastUsedAtMillis", p.lastUsedAtMillis)
                            },
                        )
                    }
                },
            )
            root.put(
                "watchFolders",
                JSONArray().apply {
                    _watchFolders.value.forEach { w ->
                        put(
                            JSONObject().apply {
                                put("id", w.id)
                                put("treeUri", w.treeUri)
                                put("label", w.label)
                                put("autoTransfer", w.autoTransfer)
                                put("lastScanMillis", w.lastScanMillis)
                                put("seenSignatures", JSONArray(w.seenSignatures.toList()))
                            },
                        )
                    }
                },
            )
            root.put(
                "favoriteDevices",
                JSONArray().apply {
                    _favoriteDevices.value.forEach { f ->
                        put(
                            JSONObject().apply {
                                put("id", f.id)
                                put("name", f.name)
                                put("platform", f.platform)
                                put("addedAtMillis", f.addedAtMillis)
                            },
                        )
                    }
                },
            )
            storeFile.writeText(root.toString(), Charsets.UTF_8)
        }
    }
}
