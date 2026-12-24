package com.example.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.FormatUtils
import com.example.core.LocalSettings
import com.example.core.StorageStatus
import com.example.data.FileCategory
import com.example.transfer.offline.DiscoveredDevice
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.transfer.online.ActiveTransferJob
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBar
import com.example.ui.theme.ShareAnyTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiveScreen(
    settings: LocalSettings,
    serverState: OfflineServerSnapshot,
    pairingPin: String,
    pendingInboxCount: Int,
    storageStatus: StorageStatus,
    nsdDevices: List<DiscoveredDevice>,
    nsdStatus: String,
    wifiDirectPeers: List<DiscoveredDevice>,
    wifiDirectStatus: String,
    wifiDirectSupported: Boolean,
    wifiDirectPermission: String,
    onlineJob: ActiveTransferJob?,
    pendingScanUrl: String,
    checkDuplicate: (String) -> Boolean,
    onConsumeScanUrl: () -> Unit,
    onStartReceiveServer: () -> Unit,
    onStopReceiveServer: () -> Unit,
    onSaveDropzonePolicy: (enabled: Boolean, maxSizeMb: Int, allowedCategories: Set<String>) -> Unit,
    onOpenInbox: () -> Unit,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onStartWifiDirect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onDownloadUrl: (String) -> Unit,
    onResumeDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onCopiedNotice: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var urlInput by remember { mutableStateOf("") }
    var pendingConfirmUrl by remember { mutableStateOf<String?>(null) }
    var pendingPeerConsent by remember { mutableStateOf<DiscoveredDevice?>(null) }

    var dzEnabled by remember(settings.dropzoneEnabled) { mutableStateOf(settings.dropzoneEnabled) }
    var dzMaxMb by remember(settings.dropzoneMaxSizeMb) { mutableIntStateOf(settings.dropzoneMaxSizeMb) }
    var dzCats by remember(settings.dropzoneAllowedCategories) { mutableStateOf(settings.dropzoneAllowedCategories) }

    LaunchedEffect(pendingScanUrl) {
        if (pendingScanUrl.isNotBlank()) {
            urlInput = pendingScanUrl
            onConsumeScanUrl()
        }
    }

    DisposableEffect(Unit) {
        onDispose { onStopDiscovery() }
    }

    val p2pPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onStartWifiDirect()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Receive Files", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                Text(
                    text = "Scan a sender QR code, download from a link, or open a browser upload dropzone over local Wi-Fi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        // Shared Inbox Shortcut
        item {
            ShareAnyCard(onClick = onOpenInbox) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.Inbox, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Shared Inbox", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                            Text(
                                if (pendingInboxCount > 0) "$pendingInboxCount incoming file(s) awaiting review" else "Approve incoming files from unknown senders & Dropzone",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    ShareAnySecondaryButton(text = "Open", onClick = onOpenInbox)
                }
            }
        }

        // Direct URL / QR Receive
        item {
            ShareAnyCard {
                SectionHeader("Receive from Link or QR")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Transfer URL (local Wi-Fi or HTTPS)") },
                    placeholder = { Text("http://192.168.1.x:8787/s/... or https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("receive_url_input"),
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShareAnySecondaryButton(
                        text = "Scan QR",
                        icon = Icons.Outlined.QrCodeScanner,
                        onClick = onOpenQrScanner,
                        modifier = Modifier.weight(1f).testTag("receive_scan_qr_button"),
                    )
                    ShareAnyPrimaryButton(
                        text = "Download",
                        icon = Icons.Outlined.Download,
                        enabled = urlInput.isNotBlank(),
                        onClick = { pendingConfirmUrl = urlInput.trim() },
                        modifier = Modifier.weight(1f).testTag("receive_download_button"),
                    )
                }
                Text(
                    text = "Downloaded files are saved safely to Downloads/ShareAny/ and never executed automatically.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        // Active Download Progress
        if (onlineJob != null && onlineJob.direction == "DOWNLOAD") {
            item {
                val pct = if (onlineJob.totalBytes > 0L) (onlineJob.bytesTransferred.toFloat() / onlineJob.totalBytes).coerceIn(0f, 1f) else 0f
                ShareAnyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(onlineJob.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        StatusPill(onlineJob.status, if (onlineJob.status == "Completed") colors.statusSuccess else colors.statusActive)
                    }
                    Spacer(Modifier.height(8.dp))
                    TransferProgressBar(pct)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${(pct * 100).toInt()}% · ${FormatUtils.formatBytes(onlineJob.bytesTransferred)} · ${FormatUtils.formatSpeed(onlineJob.speedBytesPerSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.secondaryText,
                    )
                    if (onlineJob.error.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(onlineJob.error, style = MaterialTheme.typography.bodySmall, color = colors.statusError)
                    }
                    if (onlineJob.status == "Transferring") {
                        Spacer(Modifier.height(8.dp))
                        ShareAnyDangerButton(text = "Cancel", onClick = onCancelDownload)
                    } else if (onlineJob.canResume) {
                        Spacer(Modifier.height(8.dp))
                        ShareAnyPrimaryButton(
                            text = "Resume Download",
                            onClick = onResumeDownload,
                            modifier = Modifier.testTag("resume_download_button"),
                        )
                    }
                }
            }
        }

        // Browser -> Android Upload Server
        item {
            ShareAnyCard {
                SectionHeader("Receive from Browser (Offline Wi-Fi)")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Open a temporary local upload page so any PC, Mac, Linux, or iPhone can drop files straight to this phone with zero internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Quick Receive Code", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    Text(
                        text = serverState.quickCode.ifBlank { pairingPin },
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        color = colors.primaryText,
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (!serverState.running) {
                    ShareAnyPrimaryButton(
                        text = "Start Browser Upload Page",
                        onClick = onStartReceiveServer,
                        modifier = Modifier.fillMaxWidth().testTag("start_receive_server_button"),
                    )
                } else {
                    ShareAnyDangerButton(
                        text = "Stop Upload Page",
                        icon = Icons.Outlined.Stop,
                        onClick = onStopReceiveServer,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (serverState.running && serverState.primaryUrl.isNotBlank()) {
            item {
                val activeCode = serverState.quickCode.ifBlank { pairingPin }
                QrCodeCard(
                    url = serverState.primaryUrl,
                    title = "Browser Upload Ready · Code $activeCode",
                    subtitle = "${serverState.primaryLabel} · Port ${serverState.port}",
                    onCopied = onCopiedNotice,
                )
            }
        }

        // Secure Public Upload Dropzone (drop-only, zero private file listing)
        item {
            ShareAnyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text("Secure Public Upload Dropzone", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                        Text(
                            "Drop-only link with zero access to your private files. Uploads always route to Shared Inbox.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                    }
                    Switch(
                        checked = dzEnabled,
                        onCheckedChange = {
                            dzEnabled = it
                            onSaveDropzonePolicy(it, dzMaxMb, dzCats)
                        },
                        modifier = Modifier.testTag("dropzone_toggle_switch"),
                    )
                }
                if (dzEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text("Max file size", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 50, 100, 250).forEach { mb ->
                            FilterChip(
                                selected = dzMaxMb == mb,
                                onClick = {
                                    dzMaxMb = mb
                                    onSaveDropzonePolicy(dzEnabled, mb, dzCats)
                                },
                                label = { Text("${mb} MB") },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Allowed categories (none selected = all)", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FileCategory.entries.filter { it != FileCategory.OTHER }.forEach { cat ->
                            val selected = cat.name in dzCats
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) dzCats - cat.name else dzCats + cat.name
                                    dzCats = next
                                    onSaveDropzonePolicy(dzEnabled, dzMaxMb, next)
                                },
                                label = { Text(cat.label) },
                            )
                        }
                    }
                    if (!serverState.running) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Start the Browser Upload Page above to activate your temporary Dropzone link & QR code.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText,
                        )
                    }
                }
            }
        }

        if (serverState.running && settings.dropzoneEnabled && serverState.dropzoneUrl.isNotBlank()) {
            item {
                QrCodeCard(
                    url = serverState.dropzoneUrl,
                    title = "Drop-Only Public Dropzone",
                    subtitle = "Max ${settings.dropzoneMaxSizeMb} MB · Files wait in Shared Inbox",
                    onCopied = onCopiedNotice,
                )
            }
        }

        // Smart Device Discovery (mDNS + Wi-Fi Direct)
        item {
            SectionHeader("Smart Device Discovery")
            Spacer(Modifier.height(8.dp))
            ShareAnyCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShareAnySecondaryButton(
                        text = "Scan Wi-Fi",
                        icon = Icons.Outlined.Radar,
                        onClick = onStartDiscovery,
                        modifier = Modifier.weight(1f).testTag("discover_lan_button"),
                    )
                    ShareAnySecondaryButton(
                        text = "Wi-Fi Direct",
                        icon = Icons.Outlined.Wifi,
                        onClick = {
                            if (!wifiDirectSupported) {
                                onStartWifiDirect()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, wifiDirectPermission) == PackageManager.PERMISSION_GRANTED
                                if (granted) onStartWifiDirect() else p2pPermLauncher.launch(wifiDirectPermission)
                            }
                        },
                        modifier = Modifier.weight(1f).testTag("discover_p2p_button"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("mDNS: $nsdStatus", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                Text("P2P: $wifiDirectStatus", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
            }
        }

        val combined = nsdDevices + wifiDirectPeers
        if (combined.isNotEmpty()) {
            items(combined, key = { "${it.source}_${it.serviceName}" }) { dev ->
                ShareAnyCard(onClick = { pendingPeerConsent = dev }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Devices, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(dev.displayName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text("${dev.source} · ${dev.host}", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            }
                        }
                        StatusPill(dev.status, colors.statusSuccess)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    pendingConfirmUrl?.let { targetUrl ->
        val guessedName = targetUrl.substringAfterLast('/').substringBefore('?').ifBlank { "transfer_file" }
        val isDuplicate = checkDuplicate(guessedName)
        val lowSpace = !storageStatus.sufficientFor(200L * 1024L * 1024L)
        AlertDialog(
            onDismissRequest = { pendingConfirmUrl = null },
            title = { Text("Confirm Download") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Download from:\n$targetUrl", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Available storage: ${FormatUtils.formatBytes(storageStatus.freeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lowSpace) colors.statusError else colors.secondaryText,
                    )
                    if (lowSpace) {
                        Text("Warning: Device storage is running low.", style = MaterialTheme.typography.bodySmall, color = colors.statusError)
                    }
                    if (isDuplicate) {
                        Text(
                            "Duplicate warning: A file named \"$guessedName\" already exists in Downloads/ShareAny/. Existing files will not be deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.statusActive,
                        )
                    }
                }
            },
            confirmButton = {
                ShareAnyPrimaryButton(
                    text = "Download Safely",
                    onClick = {
                        pendingConfirmUrl = null
                        onDownloadUrl(targetUrl)
                    },
                )
            },
            dismissButton = {
                ShareAnyGhostButton(text = "Cancel", onClick = { pendingConfirmUrl = null })
            },
        )
    }

    pendingPeerConsent?.let { peer ->
        AlertDialog(
            onDismissRequest = { pendingPeerConsent = null },
            title = { Text("Connect to Nearby Device?") },
            text = {
                Text(
                    "Allow SHARE ANY to target \"${peer.displayName}\" (${peer.host}) via ${peer.source}? You can still review the URL before downloading.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                ShareAnyPrimaryButton(
                    text = "Allow & Fill URL",
                    onClick = {
                        if (peer.port > 0) {
                            urlInput = "http://${peer.host}:${peer.port}/ping"
                        }
                        pendingPeerConsent = null
                    },
                )
            },
            dismissButton = {
                ShareAnyGhostButton(text = "Decline", onClick = { pendingPeerConsent = null })
            },
        )
    }
}
