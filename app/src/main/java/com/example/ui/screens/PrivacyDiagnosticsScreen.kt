package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.FormatUtils
import com.example.core.NetworkRecommendation
import com.example.core.NetworkUsageReport
import com.example.core.OneTimePairingTicket
import com.example.core.StorageStatus
import com.example.data.DiagnosticLogEntry
import com.example.data.OnlineShareSession
import com.example.data.PairedDeviceGrant
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.ui.components.EmptyStateView
import com.example.ui.components.NeutralMetricTile
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBar
import com.example.ui.theme.ShareAnyTokens

@Composable
fun PrivacyDiagnosticsScreen(
    initialTab: Int,
    isGuestMode: Boolean,
    guestDeviceId: String,
    guestSessionId: String,
    userEmail: String,
    serverState: OfflineServerSnapshot,
    shareSessions: List<OnlineShareSession>,
    pairedDevices: List<PairedDeviceGrant>,
    pairingTicket: OneTimePairingTicket?,
    usageReport: NetworkUsageReport,
    networkRecommendation: NetworkRecommendation,
    storageStatus: StorageStatus,
    diagnosticsReport: List<Pair<String, String>>,
    logs: List<DiagnosticLogEntry>,
    onBack: () -> Unit,
    onRotateSession: () -> Unit,
    onGeneratePairingTicket: () -> Unit,
    onRevokePairingTicket: () -> Unit,
    onTogglePairedRemote: (String, Boolean) -> Unit,
    onRevokePairedDevice: (String) -> Unit,
    onRevokeAllPaired: () -> Unit,
    onStopServer: () -> Unit,
    onRevokeShare: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onClearGuestHistory: () -> Unit,
    onRequestSignIn: () -> Unit,
    onRunDiagnostics: () -> Unit,
    onBuildSafeReport: () -> String,
    onExportSafeReportUri: (Context) -> Uri?,
    onClearLogs: () -> Unit,
    onCopiedNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var previewedSafeReport by remember { mutableStateOf<String?>(null) }

    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val nearbyPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }
    val nearbyGranted = ContextCompat.checkSelfPermission(context, nearbyPerm) == PackageManager.PERMISSION_GRANTED
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Privacy & Reports", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                Text(
                    if (isGuestMode) "Guest Mode · Local-only history & revocable pairing" else "Optional cloud sync enabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        ShareAnySegmentedTabs(
            tabs = listOf("Privacy & Pairing", "Reports", "Diagnostics"),
            selectedIndex = activeTab,
            onSelect = { activeTab = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Identity & Optional Sign-In
                item {
                    ShareAnyCard {
                        SectionHeader("Session Identity")
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    if (isGuestMode) "Guest Mode (No account needed)" else userEmail.ifBlank { "Google Account" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.primaryText,
                                )
                                Text(
                                    "Device ID: ${guestDeviceId.ifBlank { "local" }} · Session: ${guestSessionId.ifBlank { "active" }}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = colors.mutedText,
                                )
                            }
                            StatusPill(
                                if (isGuestMode) "Guest" else "Synced",
                                if (isGuestMode) colors.statusActive else colors.statusSuccess,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShareAnySecondaryButton(
                                text = "New ID",
                                icon = Icons.Outlined.Refresh,
                                onClick = onRotateSession,
                                modifier = Modifier.weight(1f),
                            )
                            if (isGuestMode) {
                                ShareAnyPrimaryButton(
                                    text = "Optional Sign-In",
                                    onClick = onRequestSignIn,
                                    modifier = Modifier.weight(1.3f),
                                )
                            }
                        }
                    }
                }

                // One-Time Secure Device Pairing
                item {
                    ShareAnyCard {
                        SectionHeader("One-Time Secure Device Pairing")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Generate a single-use pairing code valid for 5 minutes. Every device still requires your explicit approval before pairing or remote control is granted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        if (pairingTicket == null) {
                            ShareAnyPrimaryButton(
                                text = "Generate One-Time Code",
                                icon = Icons.Outlined.QrCode2,
                                onClick = onGeneratePairingTicket,
                                modifier = Modifier.fillMaxWidth().testTag("generate_pairing_code_button"),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ShareAnyButtonShape)
                                    .background(colors.secondaryBg)
                                    .border(1.dp, colors.border, ShareAnyButtonShape)
                                    .padding(14.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        pairingTicket.code,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = colors.primaryText,
                                    )
                                    Text(
                                        "Single-use · ${FormatUtils.formatRemainingTime(pairingTicket.expiresAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                    )
                                }
                            }
                            if (serverState.running && serverState.port > 0) {
                                Spacer(Modifier.height(10.dp))
                                val baseOrigin = serverState.primaryUrl.substringBefore("/s/")
                                val pairPayload = "$baseOrigin/pair?code=${pairingTicket.code}"
                                QrCodeCard(
                                    url = pairPayload,
                                    title = "Scan to Pair Once",
                                    subtitle = "Code ${pairingTicket.code} expires after first use or 5 min",
                                    onCopied = { onCopiedNotice("Pairing link copied.") },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            ShareAnyDangerButton(
                                text = "Revoke Code",
                                onClick = onRevokePairingTicket,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }

                // Paired Devices & Remote Transfer Control
                item {
                    SectionHeader(
                        title = "Paired Devices & Remote Control (${pairedDevices.size})",
                        trailing = if (pairedDevices.isNotEmpty()) {
                            {
                                ShareAnyGhostButton(text = "Revoke All", onClick = onRevokeAllPaired)
                            }
                        } else null,
                    )
                }
                if (pairedDevices.isEmpty()) {
                    item {
                        ShareAnyCard {
                            Text(
                                "No paired devices yet. Devices paired via one-time code appear here so you can grant or revoke remote transfer control.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedText,
                            )
                        }
                    }
                } else {
                    items(pairedDevices, key = { it.id }) { dev ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.deviceName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(
                                        "Paired ${FormatUtils.formatTimestamp(dev.createdAtMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                    )
                                }
                                ShareAnyDangerButton(
                                    text = "Revoke",
                                    onClick = { onRevokePairedDevice(dev.id) },
                                )
                            }
                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text("Allow Remote Transfer Control", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                                    Text("Permits authorized stop/cancel/status commands on active transfers.", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                                Switch(
                                    checked = dev.remoteControlGranted,
                                    onCheckedChange = { onTogglePairedRemote(dev.id, it) },
                                )
                            }
                        }
                    }
                }

                // Active Local Server & Connected Peers
                item {
                    ShareAnyCard {
                        SectionHeader("Active Local Session & Peers")
                        Spacer(Modifier.height(8.dp))
                        if (serverState.running) {
                            Text(
                                "${serverState.primaryUrl} (Port ${serverState.port})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.primaryText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "Connected devices: ${serverState.connectedPeers.size} · Downloads: ${serverState.downloadsUsed}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                            if (serverState.connectedPeers.isNotEmpty()) {
                                Spacer(Modifier.height(6.dp))
                                serverState.connectedPeers.forEach { peer ->
                                    Text("• $peer", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            ShareAnyDangerButton(
                                text = "Revoke & Stop Active Server",
                                icon = Icons.Outlined.Stop,
                                onClick = onStopServer,
                                modifier = Modifier.fillMaxWidth().testTag("privacy_revoke_server_button"),
                            )
                        } else {
                            Text(
                                "No active local server running. Private files are never exposed by default.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }

                // Shared Links (Revocable)
                item {
                    SectionHeader("Shared Links & Sessions (${shareSessions.size})")
                }
                if (shareSessions.isEmpty()) {
                    item {
                        ShareAnyCard {
                            Text("No share sessions recorded yet.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                    }
                } else {
                    items(shareSessions.take(15), key = { it.id }) { sh ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sh.summaryName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${sh.storageMode} · ${FormatUtils.formatBytes(sh.totalSize)} · Code ${sh.shareCode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                    )
                                }
                                if (sh.active) {
                                    Spacer(Modifier.width(8.dp))
                                    ShareAnySecondaryButton(text = "Revoke", onClick = { onRevokeShare(sh.id) })
                                } else {
                                    StatusPill("Revoked", colors.mutedText, showDot = false)
                                }
                            }
                        }
                    }
                }

                // Permissions & Local History Controls
                item {
                    ShareAnyCard {
                        SectionHeader("Permissions & Data Controls")
                        Spacer(Modifier.height(8.dp))
                        DiagRow("Camera (QR Scanner)", if (cameraGranted) "Granted" else "Not granted")
                        HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))
                        DiagRow("Nearby Wi-Fi / Location", if (nearbyGranted) "Granted" else "Not granted")
                        HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))
                        DiagRow("Notifications", if (notifGranted) "Granted" else "Not granted")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShareAnySecondaryButton(
                                text = "OS Settings",
                                onClick = {
                                    val i = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }
                                    runCatching { context.startActivity(i) }
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ShareAnySecondaryButton(
                                text = "History",
                                onClick = onOpenHistory,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (isGuestMode) {
                            Spacer(Modifier.height(8.dp))
                            ShareAnyDangerButton(
                                text = "Clear Local Guest History",
                                icon = Icons.Outlined.DeleteOutline,
                                onClick = onClearGuestHistory,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Network Usage Reports
                item {
                    ShareAnyCard {
                        SectionHeader("Network Usage Report")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeutralMetricTile("Today", FormatUtils.formatBytes(usageReport.todayBytes), Modifier.weight(1f))
                            NeutralMetricTile("Last 7 Days", FormatUtils.formatBytes(usageReport.weekBytes), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NeutralMetricTile("Offline LAN", FormatUtils.formatBytes(usageReport.totalOfflineBytes), Modifier.weight(1f))
                            NeutralMetricTile("Online HTTPS", FormatUtils.formatBytes(usageReport.totalOnlineBytes), Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(10.dp))
                        val total = (usageReport.totalOfflineBytes + usageReport.totalOnlineBytes).coerceAtLeast(1L)
                        val offlineRatio = (usageReport.totalOfflineBytes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                        Text(
                            "Offline share: ${(offlineRatio * 100).toInt()}% · Est. mobile data saved: ${FormatUtils.formatBytes(usageReport.estimatedCellularSavedBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(6.dp))
                        TransferProgressBar(progress = offlineRatio, color = colors.statusSuccess)
                    }
                }

                // Transfer Speed Comparison
                item {
                    SectionHeader("Transfer Speed Comparison")
                }
                if (usageReport.modeBreakdown.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.NetworkCheck,
                                title = "No speed data yet",
                                subtitle = "Complete transfers over Local Wi-Fi, Dropzone, or Online HTTPS to compare average and peak speeds.",
                            )
                        }
                    }
                } else {
                    val maxPeak = usageReport.modeBreakdown.maxOf { maxOf(it.peakBytesPerSec, it.avgBytesPerSec) }.coerceAtLeast(1.0)
                    items(usageReport.modeBreakdown, key = { it.label }) { stat ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(stat.label, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                if (stat.label == usageReport.fastestModeLabel) {
                                    StatusPill("Fastest", colors.statusSuccess, showDot = false)
                                } else {
                                    StatusPill("${stat.transferCount} transfer${if (stat.transferCount == 1) "" else "s"}", colors.mutedText, showDot = false)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            val barPct = (stat.avgBytesPerSec / maxPeak).toFloat().coerceIn(0f, 1f)
                            TransferProgressBar(progress = barPct)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Avg: ${if (stat.avgBytesPerSec > 0) FormatUtils.formatSpeed(stat.avgBytesPerSec) else "—"} · Peak: ${if (stat.peakBytesPerSec > 0) FormatUtils.formatSpeed(stat.peakBytesPerSec) else "—"} · Total: ${FormatUtils.formatBytes(stat.totalBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    ShareAnyCard {
                        SectionHeader("Connection & Storage Test")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${networkRecommendation.connectionType} · ${networkRecommendation.recommendedMode} · ${FormatUtils.formatBytes(storageStatus.freeBytes)} free",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        ShareAnyPrimaryButton(
                            text = "Run Connection Test",
                            icon = Icons.Outlined.NetworkCheck,
                            onClick = onRunDiagnostics,
                            modifier = Modifier.fillMaxWidth().testTag("run_diagnostics_button"),
                        )
                        if (diagnosticsReport.isNotEmpty()) {
                            Spacer(Modifier.height(12.dp))
                            diagnosticsReport.forEachIndexed { idx, (label, value) ->
                                if (idx > 0) HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))
                                DiagRow(label, value)
                            }
                        }
                    }
                }

                // Privacy-Safe Diagnostic Report Export
                item {
                    ShareAnyCard {
                        SectionHeader("Privacy-Safe Diagnostic Report")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Exports a sanitized summary for troubleshooting. IP octets, emails, session tokens, passcodes, pairing codes, and file URIs are automatically masked.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShareAnySecondaryButton(
                                text = "Preview",
                                icon = Icons.Outlined.Visibility,
                                onClick = { previewedSafeReport = onBuildSafeReport() },
                                modifier = Modifier.weight(1f).testTag("preview_safe_report_button"),
                            )
                            ShareAnyPrimaryButton(
                                text = "Export Report",
                                icon = Icons.Outlined.Share,
                                onClick = {
                                    val uri = onExportSafeReportUri(context)
                                    if (uri != null) {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "SHARE ANY Privacy-Safe Diagnostic Report")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share redacted diagnostic report"))
                                    } else {
                                        onCopiedNotice("Could not create diagnostic report file.")
                                    }
                                },
                                modifier = Modifier.weight(1.2f).testTag("export_safe_report_button"),
                            )
                        }
                    }
                }

                item {
                    ShareAnyCard {
                        SectionHeader("Troubleshooting & Compatibility")
                        Spacer(Modifier.height(6.dp))
                        Text("• Browser cannot open local IP? Check router AP isolation or enable Mobile Hotspot.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        Spacer(Modifier.height(4.dp))
                        Text("• Wi-Fi Direct is Android-only; macOS, iOS, and web browsers use Local Wi-Fi or Hotspot.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        Spacer(Modifier.height(4.dp))
                        Text("• Online uploads require an HTTPS receiver endpoint in Settings.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                }

                item {
                    SectionHeader(
                        title = "Transfer & Network Logs (${logs.size})",
                        trailing = {
                            Row {
                                IconButton(
                                    onClick = {
                                        val dump = logs.joinToString("\n") {
                                            "[${FormatUtils.formatTimestamp(it.timestampMillis)}] ${it.level}: ${it.message}"
                                        }
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("SHARE ANY Logs", dump))
                                        onCopiedNotice("Diagnostics logs copied.")
                                    },
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy logs", tint = colors.secondaryText)
                                }
                                IconButton(onClick = onClearLogs) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear logs", tint = colors.mutedText)
                                }
                            }
                        },
                    )
                }

                if (logs.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.NetworkCheck,
                                title = "No events logged yet",
                                subtitle = "Network changes, server starts, and transfer checks appear here automatically.",
                            )
                        }
                    }
                } else {
                    items(logs, key = { it.id }) { entry ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                StatusPill(
                                    entry.level,
                                    when (entry.level) {
                                        "ERROR" -> colors.statusError
                                        "WARN" -> colors.statusActive
                                        else -> colors.mutedText
                                    },
                                    showDot = false,
                                )
                                Text(
                                    FormatUtils.formatTimestamp(entry.timestampMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                entry.message,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = colors.primaryText,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }

    previewedSafeReport?.let { reportText ->
        AlertDialog(
            onDismissRequest = { previewedSafeReport = null },
            title = { Text("Redacted Diagnostic Report") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .clip(ShareAnyButtonShape)
                        .background(colors.secondaryBg)
                        .border(1.dp, colors.border, ShareAnyButtonShape)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                ) {
                    Text(
                        text = reportText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = colors.primaryText,
                    )
                }
            },
            confirmButton = {
                ShareAnyPrimaryButton(
                    text = "Copy Redacted",
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("SHARE ANY Redacted Report", reportText))
                        onCopiedNotice("Redacted diagnostic report copied.")
                        previewedSafeReport = null
                    },
                )
            },
            dismissButton = {
                ShareAnyGhostButton(text = "Close", onClick = { previewedSafeReport = null })
            },
        )
    }
}

@Composable
private fun DiagRow(label: String, value: String) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(
            value,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = colors.primaryText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
