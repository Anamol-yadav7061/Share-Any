package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FileCategory(val label: String) {
    PHOTO("Photos"),
    VIDEO("Videos"),
    MUSIC("Music"),
    DOCUMENT("Documents"),
    PDF("PDF"),
    ARCHIVE("Archives"),
    APK("APK"),
    TEXT("Text"),
    OTHER("Files"),
}

enum class TransferMode(val label: String, val requiresInternet: Boolean) {
    OFFLINE_HTTP("Local Wi-Fi", false),
    OFFLINE_WIFI_DIRECT("Wi-Fi Direct", false),
    ONLINE_LINK("Online Link", true),
    CLIPBOARD("Clipboard", true),
}

enum class TransferDirection(val label: String) {
    SENT("Sent"),
    RECEIVED("Received"),
}

enum class TransferStatus(val label: String) {
    QUEUED("Queued"),
    ACTIVE("Transferring"),
    PAUSED("Paused"),
    COMPLETED("Completed"),
    FAILED("Failed"),
    CANCELLED("Cancelled"),
    EXPIRED("Expired"),
}

enum class ClipboardKind(val label: String) {
    TEXT("Text"),
    LINK("Link"),
    MESSAGE("Message"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val deviceName: String = "",
    val themeMode: String = "DARK",
    val onlineEndpointUrl: String = "",
    val defaultExpiryMinutes: Long = 60L,
    val defaultDownloadLimit: Long = 10L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TransferRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fileName: String = "",
    val fileSize: Long = 0L,
    val mimeType: String = "application/octet-stream",
    val category: String = FileCategory.OTHER.name,
    val mode: String = TransferMode.OFFLINE_HTTP.name,
    val direction: String = TransferDirection.SENT.name,
    val status: String = TransferStatus.COMPLETED.name,
    val sha256: String = "",
    val peerDeviceName: String = "",
    val shareUrl: String = "",
    val localPath: String = "",
    val errorMessage: String = "",
    val expiresAtMillis: Long = 0L,
    val downloadCount: Long = 0L,
    val downloadLimit: Long = 0L,
    val passwordProtected: Boolean = false,
    val favorite: Boolean = false,
    val durationMillis: Long = 0L,
    val avgSpeedBytesPerSec: Double = 0.0,
    val peakSpeedBytesPerSec: Double = 0.0,
    val transportLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedCategory: FileCategory
        get() = FileCategory.entries.firstOrNull { it.name == category } ?: FileCategory.OTHER

    val parsedMode: TransferMode
        get() = TransferMode.entries.firstOrNull { it.name == mode } ?: TransferMode.OFFLINE_HTTP

    val parsedDirection: TransferDirection
        get() = TransferDirection.entries.firstOrNull { it.name == direction } ?: TransferDirection.SENT

    val parsedStatus: TransferStatus
        get() = TransferStatus.entries.firstOrNull { it.name == status } ?: TransferStatus.COMPLETED
}

@Keep
@IgnoreExtraProperties
data class ClipboardItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val kind: String = ClipboardKind.TEXT.name,
    val favorite: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedKind: ClipboardKind
        get() = ClipboardKind.entries.firstOrNull { it.name == kind } ?: ClipboardKind.TEXT
}

@Keep
@IgnoreExtraProperties
data class OnlineShareSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shareCode: String = "",
    val summaryName: String = "",
    val totalSize: Long = 0L,
    val itemCount: Long = 1L,
    val expiresAtMillis: Long = 0L,
    val downloadLimit: Long = 0L,
    val downloadCount: Long = 0L,
    val passwordProtected: Boolean = false,
    val passwordHash: String = "",
    val shareUrl: String = "",
    val sha256Summary: String = "",
    val storageMode: String = "LOCAL_LAN",
    val note: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
