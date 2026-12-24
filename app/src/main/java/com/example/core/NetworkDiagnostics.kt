package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import com.example.data.FileCategory
import java.io.File

data class NetworkRecommendation(
    val connectionType: String,
    val internetAvailable: Boolean,
    val metered: Boolean,
    val recommendedMode: String,
    val reason: String,
)

data class StorageStatus(
    val freeBytes: Long,
    val totalBytes: Long,
    val sufficientFor: (Long) -> Boolean,
)

/**
 * Real Network Intelligence, Storage Availability Check, Diagnostics, and
 * Smart Received File Organization helpers.
 */
object NetworkDiagnostics {
    fun analyze(context: Context, dataSaverEnabled: Boolean): NetworkRecommendation {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val network = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(network)
        val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val metered = cm?.isActiveNetworkMetered ?: false
        val hasWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val hasEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val hasCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val lanIps = FormatUtils.getLocalIpv4Addresses()

        return when {
            hasEthernet || hasWifi -> NetworkRecommendation(
                connectionType = if (hasEthernet) "Ethernet LAN" else "Wi-Fi",
                internetAvailable = hasInternet,
                metered = metered,
                recommendedMode = "Offline Local Wi-Fi",
                reason = if (lanIps.isNotEmpty()) {
                    "Zero internet usage, highest speed, works with any browser on ${lanIps.first().ip}."
                } else {
                    "Connected to Wi-Fi — enable hotspot or check router AP isolation if peers cannot connect."
                },
            )
            lanIps.any { it.label.contains("Hotspot") || it.label.contains("Wi-Fi Direct") } -> NetworkRecommendation(
                connectionType = "Hotspot / Wi-Fi Direct",
                internetAvailable = hasInternet,
                metered = metered,
                recommendedMode = "Offline Hotspot Server",
                reason = "Direct peer link detected — receivers can join your hotspot with zero internet.",
            )
            hasCellular && dataSaverEnabled -> NetworkRecommendation(
                connectionType = "Cellular (Data Saver On)",
                internetAvailable = hasInternet,
                metered = true,
                recommendedMode = "Offline Wi-Fi / Hotspot Recommended",
                reason = "Data Saver is active. Avoid large online uploads on metered cellular data.",
            )
            hasCellular -> NetworkRecommendation(
                connectionType = "Cellular Data",
                internetAvailable = hasInternet,
                metered = true,
                recommendedMode = "Online HTTPS Link (small files) or Hotspot",
                reason = "Internet available via cellular. Turn on Hotspot for large offline transfers.",
            )
            else -> NetworkRecommendation(
                connectionType = "No Active Network",
                internetAvailable = false,
                metered = false,
                recommendedMode = "Enable Hotspot or Join Wi-Fi",
                reason = "Connect both devices to the same Wi-Fi or turn on mobile hotspot to transfer offline.",
            )
        }
    }

    fun checkStorage(context: Context): StorageStatus {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            val free = stat.availableBytes
            val total = stat.totalBytes
            StorageStatus(
                freeBytes = free,
                totalBytes = total,
                sufficientFor = { needed -> needed <= 0L || free > needed + 32L * 1024L * 1024L },
            )
        }.getOrElse {
            StorageStatus(freeBytes = 0L, totalBytes = 0L, sufficientFor = { true })
        }
    }

    fun organizedSubfolderFor(baseDir: File, category: FileCategory): File =
        File(baseDir, category.label).apply { mkdirs() }
}
