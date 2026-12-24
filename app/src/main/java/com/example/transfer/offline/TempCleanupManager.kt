package com.example.transfer.offline

import android.content.Context
import com.example.core.TempCleanupRetention
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class TempCleanupSummary(
    val cacheBytes: Long = 0L,
    val partialBytes: Long = 0L,
    val archiveStagingBytes: Long = 0L,
    val fileCount: Int = 0,
) {
    val totalBytes: Long get() = cacheBytes + partialBytes + archiveStagingBytes
}

/**
 * Automatic & manual temporary file cleanup strictly scoped to app-private cache,
 * archive staging files, and incomplete `.part` download fragments.
 * Never deletes completed received files inside Downloads/ShareAny/.
 */
object TempCleanupManager {
    private fun collectTargets(context: Context): List<Pair<File, String>> {
        val list = mutableListOf<Pair<File, String>>()
        val archivesDir = File(context.cacheDir, "archives")
        if (archivesDir.exists()) {
            archivesDir.walkTopDown().filter { it.isFile }.forEach { list.add(it to "ARCHIVE") }
        }
        val legacyCacheExports = File(context.cacheDir, "ai_exports")
        if (legacyCacheExports.exists()) {
            legacyCacheExports.walkTopDown().filter { it.isFile }.forEach { list.add(it to "CACHE") }
        }
        context.cacheDir.listFiles()?.forEach { f ->
            if (f.isFile && !f.name.endsWith(".lock")) list.add(f to "CACHE")
        }
        val apkExports = File(context.cacheDir, "apk_exports")
        if (apkExports.exists()) {
            apkExports.walkTopDown().filter { it.isFile }.forEach { list.add(it to "CACHE") }
        }
        val diagExports = File(context.cacheDir, "diagnostics")
        if (diagExports.exists()) {
            diagExports.walkTopDown().filter { it.isFile }.forEach { list.add(it to "CACHE") }
        }
        val downloads = LocalHttpTransferServer.getDownloadsDirectory(context)
        if (downloads.exists()) {
            downloads.walkTopDown()
                .filter { it.isFile && it.name.endsWith(".part", ignoreCase = true) }
                .forEach { list.add(it to "PART") }
        }
        return list
    }

    suspend fun inspect(context: Context): TempCleanupSummary = withContext(Dispatchers.IO) {
        var cache = 0L
        var partial = 0L
        var archives = 0L
        var count = 0
        collectTargets(context).forEach { (file, kind) ->
            val len = file.length()
            when (kind) {
                "ARCHIVE" -> archives += len
                "PART" -> partial += len
                else -> cache += len
            }
            count++
        }
        TempCleanupSummary(
            cacheBytes = cache,
            partialBytes = partial,
            archiveStagingBytes = archives,
            fileCount = count,
        )
    }

    suspend fun cleanup(
        context: Context,
        maxAgeMillis: Long?, // null = clean all eligible temp files immediately (manual)
        nowMillis: Long = System.currentTimeMillis(),
    ): Pair<Int, Long> = withContext(Dispatchers.IO) {
        var deletedCount = 0
        var freedBytes = 0L
        collectTargets(context).forEach { (file, _) ->
            val expired = maxAgeMillis == null || (nowMillis - file.lastModified()) >= maxAgeMillis
            if (expired) {
                val len = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deletedCount++
                    freedBytes += len
                }
            }
        }
        deletedCount to freedBytes
    }

    suspend fun runScheduledIfConfigured(
        context: Context,
        retention: TempCleanupRetention,
    ): Pair<Int, Long> {
        val maxAge = retention.maxAgeMillis ?: return 0 to 0L
        return cleanup(context, maxAge)
    }
}
