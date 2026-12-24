package com.example.core

import com.example.data.FileCategory
import com.example.data.TransferDirection
import com.example.data.TransferMode
import com.example.data.TransferRecord
import com.example.data.TransferStatus
import java.security.SecureRandom

enum class ReceiverApprovalRule(val label: String, val description: String) {
    TRUSTED_ONLY(
        "Auto-accept trusted/paired",
        "Trusted & paired devices save directly; unknown senders wait in Shared Inbox.",
    ),
    ASK_EVERY_TIME(
        "Ask every time",
        "Every incoming file waits in Shared Inbox for your manual approval.",
    ),
    HOLD_ALL_IN_INBOX(
        "Hold all in Shared Inbox",
        "Quarantine all incoming files until you review and accept them.",
    ),
}

enum class NotificationProfile(val label: String, val description: String) {
    SILENT("Silent", "No alerts or sounds during transfers."),
    STANDARD("Standard", "Quiet completion and inbox notifications."),
    PRIORITY("Priority alerts", "Heads-up alerts for pairing, errors, and completions."),
    ERRORS_ONLY("Errors only", "Notify only when a transfer fails or needs attention."),
}

enum class TempCleanupRetention(val label: String, val maxAgeMillis: Long?) {
    UNSET("Choose policy", null),
    MANUAL("Manual only", null),
    HOURS_6("Older than 6 hours", 6L * 60L * 60L * 1000L),
    HOURS_24("Older than 24 hours", 24L * 60L * 60L * 1000L),
    DAYS_7("Older than 7 days", 7L * 24L * 60L * 60L * 1000L),
}

enum class HistoryDateWindow(val label: String, val maxAgeMillis: Long?) {
    ALL("Any time", null),
    TODAY("Today", 24L * 60L * 60L * 1000L),
    DAYS_7("7 days", 7L * 24L * 60L * 60L * 1000L),
    DAYS_30("30 days", 30L * 24L * 60L * 60L * 1000L),
}

enum class HistorySizeBracket(val label: String) {
    ALL("Any size"),
    SMALL("< 1 MB"),
    MEDIUM("1–50 MB"),
    LARGE("> 50 MB"),
}

enum class HistorySortOrder(val label: String) {
    NEWEST("Newest"),
    LARGEST("Largest"),
    FASTEST("Fastest"),
}

data class AdvancedHistoryQuery(
    val text: String = "",
    val direction: String = "ALL", // ALL | SENT | RECEIVED | FAVORITES
    val mode: String = "ALL", // ALL | OFFLINE | ONLINE
    val category: FileCategory? = null,
    val status: TransferStatus? = null,
    val dateWindow: HistoryDateWindow = HistoryDateWindow.ALL,
    val sizeBracket: HistorySizeBracket = HistorySizeBracket.ALL,
    val sortOrder: HistorySortOrder = HistorySortOrder.NEWEST,
)

data class OneTimePairingTicket(
    val code: String,
    val token: String,
    val expiresAtMillis: Long,
    val consumed: Boolean = false,
)

/**
 * Single-use cryptographic pairing ticket manager (5-minute TTL by default).
 * Codes are consumed immediately upon use and cannot be replayed.
 */
class OneTimePairingManager(
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val secureRandom = SecureRandom()
    private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    @Volatile private var activeTicket: OneTimePairingTicket? = null

    @Synchronized
    fun generate(ttlMinutes: Int = 5): OneTimePairingTicket {
        val code = buildString {
            repeat(6) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
        }
        val token = buildString {
            repeat(20) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
        }
        val ticket = OneTimePairingTicket(
            code = code,
            token = token,
            expiresAtMillis = clock() + ttlMinutes * 60_000L,
            consumed = false,
        )
        activeTicket = ticket
        return ticket
    }

    @Synchronized
    fun peekActive(): OneTimePairingTicket? {
        val t = activeTicket ?: return null
        if (t.consumed || clock() > t.expiresAtMillis) return null
        return t
    }

    @Synchronized
    fun consume(candidateCodeOrToken: String): Boolean {
        val clean = candidateCodeOrToken.trim().uppercase()
        val t = activeTicket ?: return false
        if (t.consumed || clock() > t.expiresAtMillis) return false
        val matches = clean == t.code.uppercase() || clean == t.token.uppercase()
        if (!matches) return false
        activeTicket = t.copy(consumed = true)
        return true
    }

    @Synchronized
    fun revoke() {
        activeTicket = null
    }
}

data class ModeSpeedStat(
    val label: String,
    val transferCount: Int,
    val avgBytesPerSec: Double,
    val peakBytesPerSec: Double,
    val totalBytes: Long,
)

data class NetworkUsageReport(
    val todayBytes: Long,
    val weekBytes: Long,
    val totalOfflineBytes: Long,
    val totalOnlineBytes: Long,
    val estimatedCellularSavedBytes: Long,
    val modeBreakdown: List<ModeSpeedStat>,
    val fastestModeLabel: String,
)

object TransferTelemetryAnalyzer {
    fun shouldAutoAccept(
        rule: ReceiverApprovalRule,
        senderIsTrustedOrPaired: Boolean,
    ): Boolean = when (rule) {
        ReceiverApprovalRule.TRUSTED_ONLY -> senderIsTrustedOrPaired
        ReceiverApprovalRule.ASK_EVERY_TIME -> false
        ReceiverApprovalRule.HOLD_ALL_IN_INBOX -> false
    }

    fun filterAndSortHistory(
        records: List<TransferRecord>,
        query: AdvancedHistoryQuery,
        nowMillis: Long = System.currentTimeMillis(),
    ): List<TransferRecord> {
        val textLower = query.text.trim().lowercase()
        val filtered = records.filter { tx ->
            val matchesText = textLower.isEmpty() ||
                tx.fileName.lowercase().contains(textLower) ||
                tx.peerDeviceName.lowercase().contains(textLower) ||
                tx.sha256.lowercase().contains(textLower) ||
                tx.transportLabel.lowercase().contains(textLower)
            val matchesDirection = when (query.direction) {
                "SENT" -> tx.parsedDirection == TransferDirection.SENT
                "RECEIVED" -> tx.parsedDirection == TransferDirection.RECEIVED
                "FAVORITES" -> tx.favorite
                else -> true
            }
            val matchesMode = when (query.mode) {
                "OFFLINE" -> !tx.parsedMode.requiresInternet
                "ONLINE" -> tx.parsedMode.requiresInternet
                else -> true
            }
            val matchesCategory = query.category == null || tx.parsedCategory == query.category
            val matchesStatus = query.status == null || tx.parsedStatus == query.status
            val ts = tx.createdAt?.toDate()?.time ?: nowMillis
            val matchesDate = query.dateWindow.maxAgeMillis?.let { (nowMillis - ts) <= it } ?: true
            val matchesSize = when (query.sizeBracket) {
                HistorySizeBracket.ALL -> true
                HistorySizeBracket.SMALL -> tx.fileSize < 1_048_576L
                HistorySizeBracket.MEDIUM -> tx.fileSize in 1_048_576L..(50L * 1_048_576L)
                HistorySizeBracket.LARGE -> tx.fileSize > 50L * 1_048_576L
            }
            matchesText && matchesDirection && matchesMode && matchesCategory && matchesStatus && matchesDate && matchesSize
        }
        return when (query.sortOrder) {
            HistorySortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            HistorySortOrder.LARGEST -> filtered.sortedByDescending { it.fileSize }
            HistorySortOrder.FASTEST -> filtered.sortedByDescending { it.avgSpeedBytesPerSec }
        }
    }

    fun buildUsageAndSpeedReport(
        records: List<TransferRecord>,
        nowMillis: Long = System.currentTimeMillis(),
    ): NetworkUsageReport {
        val dayMs = 24L * 60L * 60L * 1000L
        val weekMs = 7L * dayMs
        var today = 0L
        var week = 0L
        var offline = 0L
        var online = 0L

        records.forEach { r ->
            val ts = r.createdAt?.toDate()?.time ?: 0L
            if (ts > 0L && nowMillis - ts <= dayMs) today += r.fileSize
            if (ts > 0L && nowMillis - ts <= weekMs) week += r.fileSize
            if (r.parsedMode.requiresInternet) online += r.fileSize else offline += r.fileSize
        }

        val grouped = records.groupBy { r ->
            r.transportLabel.takeIf { it.isNotBlank() } ?: r.parsedMode.label
        }
        val modeStats = grouped.map { (label, items) ->
            val speeds = items.mapNotNull { it.avgSpeedBytesPerSec.takeIf { s -> s > 0.0 } }
            val peaks = items.mapNotNull { it.peakSpeedBytesPerSec.takeIf { s -> s > 0.0 } }
            val avg = if (speeds.isNotEmpty()) speeds.average() else 0.0
            val peak = peaks.maxOrNull() ?: speeds.maxOrNull() ?: 0.0
            ModeSpeedStat(
                label = label,
                transferCount = items.size,
                avgBytesPerSec = avg,
                peakBytesPerSec = peak,
                totalBytes = items.sumOf { it.fileSize },
            )
        }.sortedByDescending { if (it.avgBytesPerSec > 0.0) it.avgBytesPerSec else it.totalBytes.toDouble() }

        val fastest = modeStats.filter { it.avgBytesPerSec > 0.0 }.maxByOrNull { it.avgBytesPerSec }?.label.orEmpty()
        return NetworkUsageReport(
            todayBytes = today,
            weekBytes = week,
            totalOfflineBytes = offline,
            totalOnlineBytes = online,
            estimatedCellularSavedBytes = offline,
            modeBreakdown = modeStats,
            fastestModeLabel = fastest,
        )
    }
}

object DiagnosticRedactor {
    private val ipv4Regex = Regex("""\b(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})\b""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val tokenQueryRegex = Regex("""(/s/)[A-Za-z0-9_-]+""")
    private val passcodeRegex = Regex("""(?i)(passcode|password|token|secret|bearer|pin|code)\s*[:=]\s*["']?[^\s&,"']+""")
    private val uriRegex = Regex("""(content|file)://[^\s"]+""")

    fun redact(raw: String): String {
        var out = raw
        out = ipv4Regex.replace(out) { m -> "${m.groupValues[1]}.${m.groupValues[2]}.x.x" }
        out = emailRegex.replace(out, "[redacted-email]")
        out = tokenQueryRegex.replace(out, "$1[redacted-session]")
        out = passcodeRegex.replace(out) { m -> "${m.groupValues[1]}=[redacted]" }
        out = uriRegex.replace(out, "$1://[redacted-path]")
        return out
    }

    fun buildSafeReportText(
        appVersion: String,
        deviceModel: String,
        androidApi: Int,
        isGuestMode: Boolean,
        connectionSummary: String,
        recommendedMode: String,
        freeStorageLabel: String,
        approvalRuleLabel: String,
        notificationProfileLabel: String,
        cleanupRetentionLabel: String,
        dropzoneEnabled: Boolean,
        pairedCount: Int,
        pendingInboxCount: Int,
        recentLogLines: List<String>,
    ): String {
        val raw = buildString {
            appendLine("SHARE ANY — Privacy-Safe Diagnostic Report")
            appendLine("App Version: $appVersion")
            appendLine("Platform: Android API $androidApi ($deviceModel)")
            appendLine("Account Mode: ${if (isGuestMode) "Guest Mode (No Account)" else "Optional Cloud Sync"}")
            appendLine("Network: $connectionSummary")
            appendLine("Recommended Transport: $recommendedMode")
            appendLine("Free Storage: $freeStorageLabel")
            appendLine("Approval Rule: $approvalRuleLabel")
            appendLine("Notification Profile: $notificationProfileLabel")
            appendLine("Temp Cleanup Policy: $cleanupRetentionLabel")
            appendLine("Public Dropzone Enabled: $dropzoneEnabled")
            appendLine("Paired Devices: $pairedCount")
            appendLine("Pending Inbox Items: $pendingInboxCount")
            appendLine()
            appendLine("Recent Sanitized Events:")
            if (recentLogLines.isEmpty()) {
                appendLine("  (none)")
            } else {
                recentLogLines.take(25).forEach { line -> appendLine("  - $line") }
            }
            appendLine()
            appendLine("Redaction Notice: IP octets, emails, session tokens, passcodes, pairing codes, and file URIs are automatically masked.")
        }
        return redact(raw)
    }
}

data class KeyboardShortcutItem(
    val keys: String,
    val action: String,
    val scope: String,
)

object KeyboardShortcutsSpec {
    val items: List<KeyboardShortcutItem> = listOf(
        KeyboardShortcutItem("Ctrl / Cmd + 1", "Open Dashboard / Home", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + S", "Open Send Files", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + R", "Open Receive & Dropzone", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + H", "Open Activity & Advanced Search", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + I", "Open Shared Inbox", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + B", "Open Universal Clipboard", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + P", "Open Privacy, Pairing & Reports", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + ,", "Open Settings", "Android & Desktop"),
        KeyboardShortcutItem("Ctrl / Cmd + K", "Open Quick QR Scanner", "Android & Desktop"),
        KeyboardShortcutItem("Esc", "Go back / Close active overlay", "Android & Desktop"),
    )
}
