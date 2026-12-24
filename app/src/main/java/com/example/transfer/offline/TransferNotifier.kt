package com.example.transfer.offline

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.core.FormatUtils
import com.example.core.NotificationProfile

/**
 * Posts transfer, Shared Inbox, pairing, and error notifications honoring
 * the user's Custom Notification Profile and Android 13+ POST_NOTIFICATIONS permission.
 */
class TransferNotifier(private val context: Context) {
    private val chStandard = "share_any_transfers"
    private val chPriority = "share_any_priority"
    @Volatile var profile: NotificationProfile = NotificationProfile.STANDARD

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            mgr?.createNotificationChannel(
                NotificationChannel(
                    chStandard,
                    "File Transfers",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "Quiet completion and Shared Inbox updates" },
            )
            mgr?.createNotificationChannel(
                NotificationChannel(
                    chPriority,
                    "Pairing & Critical Alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply { description = "Device pairing requests and transfer failures" },
            )
        }
    }

    private fun canPost(): Boolean {
        if (profile == NotificationProfile.SILENT) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    fun notifyCompleted(title: String, fileName: String, bytes: Long) {
        if (profile == NotificationProfile.ERRORS_ONLY || !canPost()) return
        val channel = if (profile == NotificationProfile.PRIORITY) chPriority else chStandard
        val prio = if (profile == NotificationProfile.PRIORITY) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_LOW
        post(channel, prio, android.R.drawable.stat_sys_download_done, title, "$fileName (${FormatUtils.formatBytes(bytes)})")
    }

    fun notifyInboxPending(senderLabel: String, fileName: String) {
        if (profile == NotificationProfile.ERRORS_ONLY || !canPost()) return
        val channel = if (profile == NotificationProfile.PRIORITY) chPriority else chStandard
        val prio = if (profile == NotificationProfile.PRIORITY) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW
        post(channel, prio, android.R.drawable.stat_sys_download, "Approval needed", "$fileName from $senderLabel")
    }

    fun notifyPairingRequest(deviceName: String) {
        if (profile == NotificationProfile.ERRORS_ONLY || !canPost()) return
        post(chPriority, NotificationCompat.PRIORITY_HIGH, android.R.drawable.ic_dialog_info, "Pairing request", "Approve or decline $deviceName")
    }

    fun notifyError(title: String, detail: String) {
        if (!canPost()) return
        post(chPriority, NotificationCompat.PRIORITY_HIGH, android.R.drawable.stat_notify_error, title, detail)
    }

    private fun post(channel: String, priority: Int, icon: Int, title: String, text: String) {
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(priority)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify((System.currentTimeMillis() and 0xFFFF).toInt(), notification)
        }
    }
}
