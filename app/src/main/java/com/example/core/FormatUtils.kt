package com.example.core

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.FileCategory
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object FormatUtils {
    private const val STREAM_BUFFER_SIZE = 64 * 1024
    private const val TOKEN_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val secureRandom = SecureRandom()

    fun generateSecureToken(length: Int = 24): String =
        buildString(length) {
            repeat(length) { append(TOKEN_ALPHABET[secureRandom.nextInt(TOKEN_ALPHABET.length)]) }
        }

    fun generateShortCode(length: Int = 8): String =
        buildString(length) {
            repeat(length) { append(CODE_ALPHABET[secureRandom.nextInt(CODE_ALPHABET.length)]) }
        }

    fun sha256String(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.toHexString()
    }

    /** Computes SHA-256 using a fixed 64 KB buffer so large files never load into RAM. */
    fun computeStreamSha256(
        inputStream: InputStream,
        onBytesRead: ((Long) -> Unit)? = null,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var total = 0L
        inputStream.use { stream ->
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                total += read
                onBytesRead?.invoke(total)
            }
        }
        return digest.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String {
        val chars = CharArray(size * 2)
        val hex = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            chars[i * 2] = hex[v ushr 4]
            chars[i * 2 + 1] = hex[v and 0x0F]
        }
        return String(chars)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val unit = 1024.0
        val exp = (ln(bytes.toDouble()) / ln(unit)).toInt().coerceIn(1, 5)
        val suffix = "KMGTPE"[exp - 1]
        return String.format(Locale.US, "%.1f %sB", bytes / unit.pow(exp.toDouble()), suffix)
    }

    fun formatSpeed(bytesPerSecond: Double): String {
        if (bytesPerSecond <= 0.0) return "0 B/s"
        return "${formatBytes(bytesPerSecond.toLong())}/s"
    }

    fun formatEta(remainingBytes: Long, bytesPerSecond: Double): String {
        if (remainingBytes <= 0L) return "0s"
        if (bytesPerSecond <= 1.0) return "Calculating"
        val seconds = (remainingBytes / bytesPerSecond).toLong().coerceAtLeast(1L)
        return when {
            seconds < 60L -> "${seconds}s left"
            seconds < 3600L -> "${seconds / 60}m ${seconds % 60}s left"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m left"
        }
    }

    fun formatRemainingTime(expiresAtMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (expiresAtMillis <= 0L) return "No expiry"
        val diff = expiresAtMillis - nowMillis
        if (diff <= 0L) return "Expired"
        val mins = diff / 60_000L
        return when {
            mins < 1L -> "< 1m left"
            mins < 60L -> "${mins}m left"
            mins < 1440L -> "${mins / 60}h ${mins % 60}m left"
            else -> "${mins / 1440}d ${(mins % 1440) / 60}h left"
        }
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "Just now"
        val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun detectCategory(fileName: String, mimeType: String?): FileCategory {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        val mime = mimeType.orEmpty().lowercase(Locale.US)
        return when {
            mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp") -> FileCategory.PHOTO
            mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "m4v") -> FileCategory.VIDEO
            mime.startsWith("audio/") || ext in setOf("mp3", "wav", "m4a", "flac", "ogg", "aac") -> FileCategory.MUSIC
            mime == "application/pdf" || ext == "pdf" -> FileCategory.PDF
            ext == "apk" || mime == "application/vnd.android.package-archive" -> FileCategory.APK
            ext in setOf("zip", "rar", "7z", "tar", "gz", "bz2") || mime.contains("zip") -> FileCategory.ARCHIVE
            ext in setOf("txt", "md", "csv", "json", "xml", "log") || mime.startsWith("text/") -> FileCategory.TEXT
            ext in setOf("doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "rtf") -> FileCategory.DOCUMENT
            else -> FileCategory.OTHER
        }
    }

    fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\')
            .replace(Regex("[^a-zA-Z0-9._\\-() ]"), "_")
            .trim()
        return base.ifBlank { "file_${System.currentTimeMillis()}" }.take(180)
    }

    fun queryDisplayNameAndSize(contentResolver: ContentResolver, uri: Uri): Pair<String, Long> {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "shared_file"
        var size = -1L
        runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) name = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                    }
                }
        }
        return sanitizeFileName(name) to size.coerceAtLeast(0L)
    }

    data class LocalNetworkAddress(val ip: String, val interfaceName: String, val label: String)

    /** Enumerates active non-loopback IPv4 addresses for LAN, Hotspot, or Wi-Fi Direct transfers. */
    fun getLocalIpv4Addresses(): List<LocalNetworkAddress> {
        val results = mutableListOf<LocalNetworkAddress>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            for (nif in interfaces) {
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                for (addr in addrs) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress ?: continue
                        val name = nif.name.lowercase(Locale.US)
                        val label = when {
                            name.startsWith("p2p") -> "Wi-Fi Direct"
                            name.startsWith("ap") || name.startsWith("swlan") || ip.startsWith("192.168.43.") || ip.startsWith("192.168.49.") -> "Hotspot / P2P"
                            name.startsWith("wlan") -> "Local Wi-Fi"
                            name.startsWith("eth") -> "Ethernet LAN"
                            else -> "Local Network"
                        }
                        results.add(LocalNetworkAddress(ip = ip, interfaceName = nif.name, label = label))
                    }
                }
            }
        }
        return results.sortedBy {
            when (it.label) {
                "Local Wi-Fi" -> 0
                "Hotspot / P2P" -> 1
                "Wi-Fi Direct" -> 2
                else -> 3
            }
        }
    }

    fun isSafeHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
    }

    fun isLocalNetworkHost(url: String): Boolean {
        val host = runCatching { java.net.URI(url.trim()).host?.lowercase(Locale.US).orEmpty() }.getOrDefault("")
        return host == "localhost" ||
            host == "127.0.0.1" ||
            host.startsWith("192.168.") ||
            host.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*").matches(host)
    }
}
