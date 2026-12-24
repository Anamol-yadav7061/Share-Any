package com.example.transfer.online

import android.content.Context
import com.example.core.FormatUtils
import com.example.core.NetworkDiagnostics
import com.example.transfer.offline.LocalHttpTransferServer
import com.example.transfer.offline.SharedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ActiveTransferJob(
    val id: String,
    val fileName: String,
    val direction: String, // "UPLOAD" | "DOWNLOAD"
    val totalBytes: Long,
    val bytesTransferred: Long,
    val speedBytesPerSec: Double,
    val status: String, // "Transferring" | "Completed" | "Failed" | "Cancelled"
    val sha256: String = "",
    val shareUrl: String = "",
    val localPath: String = "",
    val sourceUrl: String = "",
    val canResume: Boolean = false,
    val error: String = "",
)

/**
 * Separate online transfer engine using streaming OkHttp requests.
 * Supports real HTTPS object-storage uploads AND resumable HTTP/HTTPS downloads
 * (for both online links and local LAN receiver links) without loading large files into RAM.
 */
class OnlineTransferEngine(private val context: Context) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private var activeCall: Call? = null
    @Volatile private var cancelledFlag = false

    private val _job = MutableStateFlow<ActiveTransferJob?>(null)
    val job: StateFlow<ActiveTransferJob?> = _job.asStateFlow()

    fun cancelActive() {
        cancelledFlag = true
        activeCall?.cancel()
        _job.value = _job.value?.copy(status = "Cancelled", speedBytesPerSec = 0.0)
    }

    /**
     * Streams a file via HTTPS POST to a user-configured Share Any Web Receiver / Object Storage endpoint.
     * Never simulates progress or stores large binaries in Firestore.
     */
    suspend fun probeEndpoint(url: String): Result<String> = withContext(Dispatchers.IO) {
        val clean = url.trim().trimEnd('/')
        if (!FormatUtils.isSafeHttpUrl(clean)) {
            return@withContext Result.failure(IllegalArgumentException("Invalid URL."))
        }
        runCatching {
            val target = if (clean.endsWith("/ping") || clean.endsWith("/health")) clean else "$clean/ping"
            val req = Request.Builder().url(target).get().build()
            val start = System.currentTimeMillis()
            client.newCall(req).execute().use { resp ->
                val ms = System.currentTimeMillis() - start
                if (resp.isSuccessful) "HTTP ${resp.code} OK (${ms} ms)"
                else throw IllegalStateException("HTTP ${resp.code} (${ms} ms)")
            }
        }
    }

    suspend fun uploadToEndpoint(
        endpointBaseUrl: String,
        item: SharedFileItem,
        expiryMinutes: Int,
        downloadLimit: Int,
        passcode: String,
        note: String = "",
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanBase = endpointBaseUrl.trim().trimEnd('/')
        if (!cleanBase.startsWith("https://", ignoreCase = true) &&
            !FormatUtils.isLocalNetworkHost(cleanBase)
        ) {
            return@withContext Result.failure(
                IllegalArgumentException("Online uploads require an HTTPS endpoint URL."),
            )
        }
        cancelledFlag = false
        val jobId = "up_${System.nanoTime()}"
        val startMs = System.currentTimeMillis()
        _job.value = ActiveTransferJob(
            id = jobId,
            fileName = item.name,
            direction = "UPLOAD",
            totalBytes = item.size,
            bytesTransferred = 0L,
            speedBytesPerSec = 0.0,
            status = "Transferring",
            sha256 = item.sha256,
        )

        try {
            val encodedName = URLEncoder.encode(item.name, "UTF-8")
            val uploadUrl = "$cleanBase/api/upload?name=$encodedName&expiryMinutes=$expiryMinutes&downloadLimit=$downloadLimit"
            val mediaType = item.mimeType.toMediaTypeOrNull()

            val body = object : RequestBody() {
                override fun contentType(): MediaType? = mediaType
                override fun contentLength(): Long = if (item.size > 0L) item.size else -1L
                override fun writeTo(sink: BufferedSink) {
                    val stream = context.contentResolver.openInputStream(item.uri)
                        ?: throw IllegalStateException("Unable to read selected file.")
                    val buffer = ByteArray(64 * 1024)
                    var sent = 0L
                    var lastTick = System.currentTimeMillis()
                    stream.use { input ->
                        while (!cancelledFlag) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            sink.write(buffer, 0, read)
                            sent += read
                            val now = System.currentTimeMillis()
                            if (now - lastTick >= 150L) {
                                val elapsed = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                _job.value = _job.value?.copy(
                                    bytesTransferred = sent,
                                    speedBytesPerSec = sent / elapsed,
                                )
                                lastTick = now
                            }
                        }
                    }
                    if (cancelledFlag) throw IllegalStateException("Upload cancelled.")
                }
            }

            val reqBuilder = Request.Builder()
                .url(uploadUrl)
                .post(body)
                .header("X-File-Name", item.name)
            if (item.sha256.isNotBlank()) reqBuilder.header("X-SHA256", item.sha256)
            if (passcode.isNotBlank()) reqBuilder.header("X-Passcode-Hash", FormatUtils.sha256String(passcode))
            if (note.isNotBlank()) reqBuilder.header("X-Transfer-Note", note.take(300))

            val call = client.newCall(reqBuilder.build())
            activeCall = call
            val response = call.execute()
            response.use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw IllegalStateException("Upload rejected (HTTP ${resp.code}): ${text.take(180)}")
                }
                val shareUrl = runCatching {
                    JSONObject(text).optString("downloadUrl").ifBlank { JSONObject(text).optString("url") }
                }.getOrDefault("").ifBlank { cleanBase }

                val elapsed = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000.0
                _job.value = _job.value?.copy(
                    bytesTransferred = item.size,
                    speedBytesPerSec = item.size / elapsed,
                    status = "Completed",
                    shareUrl = shareUrl,
                )
                Result.success(shareUrl)
            }
        } catch (e: Exception) {
            val status = if (cancelledFlag) "Cancelled" else "Failed"
            _job.value = _job.value?.copy(
                status = status,
                speedBytesPerSec = 0.0,
                error = e.message ?: "Upload failed.",
            )
            Result.failure(e)
        } finally {
            activeCall = null
        }
    }

    /**
     * Streams a remote HTTP/HTTPS file directly to app Downloads/ShareAny/ with real progress,
     * SHA-256 verification, and resume support (never auto-executes received files).
     */
    suspend fun downloadFile(
        url: String,
        fallbackName: String = "received_file",
        resumePartFile: Boolean = false,
        autoOrganize: Boolean = true,
    ): Result<File> =
        withContext(Dispatchers.IO) {
            val trimmed = url.trim()
            if (!FormatUtils.isSafeHttpUrl(trimmed)) {
                return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// download URL."))
            }
            if (trimmed.startsWith("http://", ignoreCase = true) && !FormatUtils.isLocalNetworkHost(trimmed)) {
                return@withContext Result.failure(IllegalArgumentException("Public internet downloads must use HTTPS."))
            }
            cancelledFlag = false
            val jobId = "dl_${System.nanoTime()}"
            val startMs = System.currentTimeMillis()
            val partKey = FormatUtils.sha256String(trimmed).take(16)
            val cacheDir = File(context.cacheDir, "partial_downloads").apply { mkdirs() }
            val partFile = File(cacheDir, "$partKey.part")
            val existingBytes = if (resumePartFile && partFile.exists()) partFile.length() else 0L
            if (!resumePartFile && partFile.exists()) {
                runCatching { partFile.delete() }
            }

            _job.value = ActiveTransferJob(
                id = jobId,
                fileName = fallbackName,
                direction = "DOWNLOAD",
                totalBytes = 0L,
                bytesTransferred = existingBytes,
                speedBytesPerSec = 0.0,
                status = "Transferring",
                sourceUrl = trimmed,
                canResume = false,
            )
            var finalFile: File? = null
            try {
                val reqBuilder = Request.Builder().url(trimmed).get()
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }
                val call = client.newCall(reqBuilder.build())
                activeCall = call
                val response = call.execute()
                response.use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        throw IllegalStateException("Download failed (HTTP ${resp.code}).")
                    }
                    val resumed = resp.code == 206 && existingBytes > 0L
                    val body = resp.body ?: throw IllegalStateException("Empty response body.")
                    val disp = resp.header("Content-Disposition").orEmpty()
                    val headerName = Regex("filename=\"?([^\";]+)\"?").find(disp)?.groupValues?.getOrNull(1)
                    val targetName = FormatUtils.sanitizeFileName(
                        headerName ?: trimmed.substringBefore('?').substringAfterLast('/').ifBlank { fallbackName },
                    )
                    val expectedSha = resp.header("X-SHA256").orEmpty()
                    val remoteRemaining = body.contentLength().coerceAtLeast(0L)
                    val total = if (resumed && remoteRemaining > 0L) existingBytes + remoteRemaining else remoteRemaining

                    val storage = NetworkDiagnostics.checkStorage(context)
                    if (total > existingBytes && !storage.sufficientFor(total - existingBytes)) {
                        throw IllegalStateException("Not enough free storage (${FormatUtils.formatBytes(storage.freeBytes)} available).")
                    }

                    _job.value = _job.value?.copy(
                        fileName = targetName,
                        totalBytes = total,
                        bytesTransferred = if (resumed) existingBytes else 0L,
                    )

                    val buffer = ByteArray(64 * 1024)
                    var sessionRead = 0L
                    val baseOffset = if (resumed) existingBytes else 0L
                    var lastTick = startMs

                    body.byteStream().use { input ->
                        FileOutputStream(partFile, resumed).use { fos ->
                            while (!cancelledFlag) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                fos.write(buffer, 0, read)
                                sessionRead += read
                                val now = System.currentTimeMillis()
                                if (now - lastTick >= 150L) {
                                    val elapsed = ((now - startMs).coerceAtLeast(1L)) / 1000.0
                                    _job.value = _job.value?.copy(
                                        bytesTransferred = baseOffset + sessionRead,
                                        speedBytesPerSec = sessionRead / elapsed,
                                    )
                                    lastTick = now
                                }
                            }
                        }
                    }
                    if (cancelledFlag) {
                        throw IllegalStateException("Download paused. You can resume from ${FormatUtils.formatBytes(partFile.length())}.")
                    }

                    val actualSha = partFile.inputStream().use { FormatUtils.computeStreamSha256(it) }
                    if (expectedSha.isNotBlank() && !actualSha.equals(expectedSha, ignoreCase = true)) {
                        runCatching { partFile.delete() }
                        throw IllegalStateException("SHA-256 integrity mismatch! Corrupted file discarded.")
                    }

                    val baseDir = LocalHttpTransferServer.getDownloadsDirectory(context)
                    val destDir = if (autoOrganize) {
                        NetworkDiagnostics.organizedSubfolderFor(baseDir, FormatUtils.detectCategory(targetName, null))
                    } else {
                        baseDir
                    }
                    val dest = LocalHttpTransferServer.uniqueTargetFile(destDir, targetName)
                    finalFile = dest
                    if (!partFile.renameTo(dest)) {
                        partFile.copyTo(dest, overwrite = true)
                        partFile.delete()
                    }

                    val elapsed = ((System.currentTimeMillis() - startMs).coerceAtLeast(1L)) / 1000.0
                    _job.value = _job.value?.copy(
                        fileName = dest.name,
                        totalBytes = dest.length(),
                        bytesTransferred = dest.length(),
                        speedBytesPerSec = sessionRead / elapsed,
                        status = "Completed",
                        sha256 = actualSha,
                        localPath = dest.absolutePath,
                        canResume = false,
                    )
                    Result.success(dest)
                }
            } catch (e: Exception) {
                val hasPartial = partFile.exists() && partFile.length() > 0L
                _job.value = _job.value?.copy(
                    status = if (cancelledFlag) "Paused" else "Failed",
                    bytesTransferred = if (hasPartial) partFile.length() else (_job.value?.bytesTransferred ?: 0L),
                    speedBytesPerSec = 0.0,
                    canResume = hasPartial,
                    error = e.message ?: "Download failed.",
                )
                Result.failure(e)
            } finally {
                activeCall = null
            }
        }
}
