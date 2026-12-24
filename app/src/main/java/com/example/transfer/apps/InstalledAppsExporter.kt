package com.example.transfer.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import com.example.core.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

enum class ApkExportFormat(val label: String, val extension: String) {
    STANDARD_APK("Standard APK", "apk"),
    SPLIT_ZIP("Split APK (.zip)", "zip"),
    XAPK("XAPK Archive (.xapk)", "xapk"),
}

data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val totalSizeBytes: Long,
    val baseApkPath: String,
    val splitApkPaths: List<String>,
    val systemApp: Boolean,
    val readable: Boolean,
    val icon: Drawable?,
) {
    val hasSplits: Boolean get() = splitApkPaths.isNotEmpty()
    val packageTypeLabel: String
        get() = if (hasSplits) "Split APK (${splitApkPaths.size + 1} parts)" else "Single APK"
}

data class ApkExportResult(
    val file: File,
    val uri: Uri,
    val format: ApkExportFormat,
    val sizeBytes: Long,
    val sha256: String,
    val includedParts: Int,
)

/**
 * Real Android PackageManager inspector and zero-modification APK / Split-APK / XAPK exporter.
 * Preserves original APK bytes and signing blocks untouched.
 * Never claims inaccessible/protected packages can be exported.
 */
object InstalledAppsExporter {
    private const val BUFFER_SIZE = 64 * 1024

    suspend fun loadInstalledApps(
        context: Context,
        includeSystemApps: Boolean,
    ): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launchIntent, 0)
        }.map { it.activityInfo.packageName }.toSet()

        val entries = mutableListOf<InstalledAppEntry>()
        for (pkg in resolvedPackages) {
            runCatching {
                val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                val appInfo = pkgInfo.applicationInfo ?: return@runCatching
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0
                if (!includeSystemApps && isSystem) return@runCatching

                val basePath = appInfo.sourceDir.orEmpty()
                val splitPaths = appInfo.splitSourceDirs?.toList().orEmpty()
                val baseFile = File(basePath)
                val allFiles = listOf(baseFile) + splitPaths.map { File(it) }
                val readable = baseFile.exists() && baseFile.canRead() && allFiles.all { it.exists() && it.canRead() }
                val totalSize = allFiles.sumOf { if (it.exists()) it.length() else 0L }
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pkgInfo.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    pkgInfo.versionCode.toLong()
                }
                val label = appInfo.loadLabel(pm).toString().ifBlank { pkg }
                val icon = runCatching { appInfo.loadIcon(pm) }.getOrNull()

                entries.add(
                    InstalledAppEntry(
                        appName = label,
                        packageName = pkg,
                        versionName = pkgInfo.versionName ?: "1.0",
                        versionCode = versionCode,
                        totalSizeBytes = totalSize,
                        baseApkPath = basePath,
                        splitApkPaths = splitPaths,
                        systemApp = isSystem,
                        readable = readable,
                        icon = icon,
                    ),
                )
            }
        }
        entries.sortedBy { it.appName.lowercase() }
    }

    suspend fun exportApp(
        context: Context,
        app: InstalledAppEntry,
        requestedFormat: ApkExportFormat,
    ): Result<ApkExportResult> = withContext(Dispatchers.IO) {
        if (!app.readable) {
            return@withContext Result.failure(
                SecurityException("Android restricts read access to ${app.appName}'s package files."),
            )
        }
        val effectiveFormat = if (app.hasSplits && requestedFormat == ApkExportFormat.STANDARD_APK) {
            return@withContext Result.failure(
                IllegalStateException("${app.appName} uses ${app.splitApkPaths.size} split APKs. Export as Split APK (.zip) or XAPK so required ABI/language/density splits stay intact."),
            )
        } else {
            requestedFormat
        }

        val exportDir = File(context.cacheDir, "exported_apps").apply { mkdirs() }
        val baseFileName = FormatUtils.sanitizeFileName("${app.appName}_${app.versionName}")
        val outFile = File(exportDir, "$baseFileName.${effectiveFormat.extension}")

        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(BUFFER_SIZE)
            var included = 0

            if (effectiveFormat == ApkExportFormat.STANDARD_APK) {
                FileInputStream(File(app.baseApkPath)).use { input ->
                    FileOutputStream(outFile).use { output ->
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            output.write(buf, 0, r)
                            digest.update(buf, 0, r)
                        }
                    }
                }
                included = 1
            } else {
                // Build ZIP or XAPK archive preserving original untouched APKs + manifest.json
                val splitEntriesJson = JSONArray()
                FileOutputStream(outFile).use { fos ->
                    ZipOutputStream(fos).use { zos ->
                        val baseEntryName = if (effectiveFormat == ApkExportFormat.XAPK) "${app.packageName}.apk" else "base.apk"
                        addFileToZip(zos, File(app.baseApkPath), baseEntryName, buf)
                        splitEntriesJson.put(JSONObject().put("file", baseEntryName).put("id", "base"))
                        included++

                        app.splitApkPaths.forEachIndexed { idx, splitPath ->
                            val splitFile = File(splitPath)
                            if (splitFile.exists() && splitFile.canRead()) {
                                val entryName = splitFile.name.ifBlank { "split_$idx.apk" }
                                addFileToZip(zos, splitFile, entryName, buf)
                                splitEntriesJson.put(JSONObject().put("file", entryName).put("id", entryName.removeSuffix(".apk")))
                                included++
                            }
                        }

                        val manifest = JSONObject().apply {
                            put("xapk_version", 2)
                            put("package_name", app.packageName)
                            put("name", app.appName)
                            put("version_code", app.versionCode.toString())
                            put("version_name", app.versionName)
                            put("total_size", app.totalSizeBytes)
                            put("split_apks", splitEntriesJson)
                            put("exported_by", "SHARE ANY")
                            put("note", "Original APK signatures preserved untouched. Never auto-executed.")
                        }.toString(2).toByteArray(Charsets.UTF_8)

                        zos.putNextEntry(ZipEntry("manifest.json"))
                        zos.write(manifest)
                        zos.closeEntry()
                    }
                }
                FileInputStream(outFile).use { input ->
                    while (true) {
                        val r = input.read(buf)
                        if (r <= 0) break
                        digest.update(buf, 0, r)
                    }
                }
            }

            val hex = digest.digest().joinToString("") { "%02x".format(it) }
            Result.success(
                ApkExportResult(
                    file = outFile,
                    uri = Uri.fromFile(outFile),
                    format = effectiveFormat,
                    sizeBytes = outFile.length(),
                    sha256 = hex,
                    includedParts = included,
                ),
            )
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            Result.failure(e)
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, src: File, entryName: String, buf: ByteArray) {
        zos.putNextEntry(ZipEntry(entryName))
        FileInputStream(src).use { input ->
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                zos.write(buf, 0, r)
            }
        }
        zos.closeEntry()
    }
}
