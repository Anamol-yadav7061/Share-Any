package com.example.transfer.offline

import android.content.Context
import android.net.Uri
import com.example.core.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ArchiveEntrySummary(
    val name: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
)

data class ArchiveCreateResult(
    val file: File,
    val sizeBytes: Long,
    val entryCount: Int,
    val sha256: String,
)

data class ArchiveExtractResult(
    val outputDir: File,
    val extractedFiles: Int,
    val totalBytes: Long,
)

/**
 * Smart Archive Manager using streaming 64 KB buffers.
 * Enforces strict path traversal (Zip Slip) validation, entry-count caps, and
 * uncompressed expansion limits to keep extraction safe.
 */
object ArchiveManager {
    private const val BUFFER_SIZE = 64 * 1024
    const val MAX_ENTRIES = 1_000
    const val MAX_UNCOMPRESSED_BYTES = 512L * 1024L * 1024L // 512 MB safety ceiling

    fun isSafeEntryPath(baseDir: File, entryName: String): File? {
        if (entryName.startsWith('/') || entryName.startsWith('\\')) return null
        val cleaned = entryName.replace('\\', '/')
        if (cleaned.isEmpty() || cleaned.contains("../") || cleaned == "..") return null
        val candidate = File(baseDir, cleaned)
        val baseCanonical = runCatching { baseDir.canonicalPath }.getOrNull() ?: return null
        val targetCanonical = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return if (targetCanonical.startsWith(baseCanonical + File.separator)) candidate else null
    }

    suspend fun createZipArchive(
        context: Context,
        items: List<SharedFileItem>,
        archiveName: String = "share_any_bundle_${System.currentTimeMillis()}.zip",
    ): Result<ArchiveCreateResult> = withContext(Dispatchers.IO) {
        runCatching {
            require(items.isNotEmpty()) { "Queue at least one file before creating an archive." }
            val outDir = File(context.cacheDir, "archives").apply { mkdirs() }
            val safeName = FormatUtils.sanitizeFileName(
                if (archiveName.endsWith(".zip", true)) archiveName else "$archiveName.zip",
            )
            val zipFile = File(outDir, safeName)
            val usedNames = mutableSetOf<String>()
            val buffer = ByteArray(BUFFER_SIZE)
            var count = 0

            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                items.forEach { item ->
                    val raw = FormatUtils.sanitizeFileName(item.name)
                    var entryName = raw
                    var idx = 1
                    while (!usedNames.add(entryName.lowercase())) {
                        val stem = raw.substringBeforeLast('.', raw)
                        val ext = raw.substringAfterLast('.', "")
                        entryName = if (ext.isNotEmpty() && ext != raw) "${stem}_$idx.$ext" else "${stem}_$idx"
                        idx++
                    }
                    context.contentResolver.openInputStream(item.uri)?.use { input ->
                        zos.putNextEntry(ZipEntry(entryName))
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            zos.write(buffer, 0, read)
                        }
                        zos.closeEntry()
                        count++
                    }
                }
            }
            require(count > 0) { "No readable files were available to archive." }
            val sha = zipFile.inputStream().use { FormatUtils.computeStreamSha256(it) }
            ArchiveCreateResult(
                file = zipFile,
                sizeBytes = zipFile.length(),
                entryCount = count,
                sha256 = sha,
            )
        }
    }

    suspend fun inspectZip(context: Context, uri: Uri): Result<List<ArchiveEntrySummary>> = withContext(Dispatchers.IO) {
        runCatching {
            val list = mutableListOf<ArchiveEntrySummary>()
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Could not open archive stream.")
            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && list.size < MAX_ENTRIES) {
                    list.add(
                        ArchiveEntrySummary(
                            name = entry.name,
                            sizeBytes = entry.size.coerceAtLeast(0L),
                            isDirectory = entry.isDirectory,
                        ),
                    )
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            list
        }
    }

    suspend fun extractZipSafely(
        context: Context,
        uri: Uri,
        archiveLabel: String,
    ): Result<ArchiveExtractResult> = withContext(Dispatchers.IO) {
        runCatching {
            val baseDownloads = LocalHttpTransferServer.getDownloadsDirectory(context)
            val folderStem = FormatUtils.sanitizeFileName(archiveLabel.substringBeforeLast('.', "extracted")).take(40)
            val outDir = File(File(baseDownloads, "Archives"), "${folderStem}_${FormatUtils.generateShortCode(4)}").apply { mkdirs() }

            val input = context.contentResolver.openInputStream(uri)
                ?: error("Could not open archive stream.")
            val buffer = ByteArray(BUFFER_SIZE)
            var entriesCount = 0
            var totalWritten = 0L

            ZipInputStream(BufferedInputStream(input)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entriesCount++
                    if (entriesCount > MAX_ENTRIES) error("Archive exceeds safety limit of $MAX_ENTRIES entries.")
                    val safeTarget = isSafeEntryPath(outDir, entry.name)
                        ?: error("Blocked unsafe path in archive: ${entry.name}")
                    if (entry.isDirectory) {
                        safeTarget.mkdirs()
                    } else {
                        safeTarget.parentFile?.mkdirs()
                        FileOutputStream(safeTarget).use { fos ->
                            while (true) {
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                totalWritten += read
                                if (totalWritten > MAX_UNCOMPRESSED_BYTES) {
                                    error("Archive exceeds safe extraction limit (512 MB).")
                                }
                                fos.write(buffer, 0, read)
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            ArchiveExtractResult(
                outputDir = outDir,
                extractedFiles = entriesCount,
                totalBytes = totalWritten,
            )
        }
    }
}
