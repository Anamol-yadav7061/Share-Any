package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.core.LocalSettings
import com.example.data.ScheduledTransfer
import com.example.transfer.offline.DiscoveredDevice
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.transfer.offline.SharedFileItem
import com.example.transfer.online.ActiveTransferJob
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FilePreviewSheet
import com.example.ui.components.PreviewTarget
import com.example.ui.components.QrCodeCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBar
import com.example.ui.components.iconForCategory
import com.example.ui.theme.ShareAnyTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SendTransferScreen(
    initialOfflineMode: Boolean,
    settings: LocalSettings,
    selectedFiles: List<SharedFileItem>,
    serverState: OfflineServerSnapshot,
    onlineJob: ActiveTransferJob?,
    nsdDevices: List<DiscoveredDevice>,
    scheduledTransfers: List<ScheduledTransfer>,
    onAddFiles: (List<android.net.Uri>) -> Unit,
    onAddFolder: (android.net.Uri) -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearFiles: () -> Unit,
    onStartOffline: (expiryMinutes: Int, downloadLimit: Int, passcode: String, allowUpload: Boolean, note: String) -> Unit,
    onStopOffline: () -> Unit,
    onCancelOfflineTransfer: (String) -> Unit,
    onUploadOnline: (expiryMinutes: Int, downloadLimit: Int, passcode: String, note: String) -> Unit,
    onCancelOnline: () -> Unit,
    onScheduleQueue: (delayMinutes: Int, mode: String, expiryMinutes: Int, downloadLimit: Int, passcode: String, note: String) -> Unit,
    onCancelScheduled: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCopiedNotice: () -> Unit,
    onStatusNotice: (String) -> Unit,
) {
    val colors = ShareAnyTokens.colors
    var offlineMode by remember(initialOfflineMode) { mutableStateOf(initialOfflineMode) }
    var expiryMinutes by remember(settings.defaultExpiryMinutes) { mutableIntStateOf(settings.defaultExpiryMinutes) }
    var downloadLimit by remember(settings.defaultDownloadLimit) { mutableIntStateOf(settings.defaultDownloadLimit) }
    var passwordEnabled by remember(settings.defaultPasswordEnabled) { mutableStateOf(settings.defaultPasswordEnabled) }
    var passcode by remember { mutableStateOf("") }
    var transferNote by remember { mutableStateOf("") }
    var allowBrowserUpload by remember { mutableStateOf(true) }
    var selectedTargets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var previewTarget by remember { mutableStateOf<PreviewTarget?>(null) }
    var queueFilterIndex by remember { mutableIntStateOf(0) }
    val queueFilterLabels = remember { listOf("All", "Images", "Videos", "Docs", "Apps", "Archives") }
    val filteredQueue = remember(selectedFiles, queueFilterIndex) {
        when (queueFilterIndex) {
            1 -> selectedFiles.filter { it.category.name == "PHOTO" }
            2 -> selectedFiles.filter { it.category.name == "VIDEO" }
            3 -> selectedFiles.filter { it.category.name == "PDF" || it.category.name == "DOCUMENT" || it.category.name == "TEXT" }
            4 -> selectedFiles.filter { it.category.name == "APK" }
            5 -> selectedFiles.filter { it.category.name == "ARCHIVE" }
            else -> selectedFiles
        }
    }

    val availableTargets = remember(settings.trustedDevices, nsdDevices) {
        (listOf("My Other Devices") + settings.trustedDevices + nsdDevices.map { it.displayName }).distinct()
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) onAddFiles(uris)
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) onAddFiles(uris)
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onAddFolder(uri)
    }

    val totalBytes = selectedFiles.sumOf { it.size }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Send Files", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                Text(
                    text = "Stream files directly with SHA-256 verification. Receivers only need a browser.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        // Offline vs Online mode selector
        item {
            ShareAnySegmentedTabs(
                tabs = listOf("Offline (Wi-Fi)", "Online (HTTPS)"),
                selectedIndex = if (offlineMode) 0 else 1,
                onSelect = { offlineMode = it == 0 },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Pickers
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShareAnySecondaryButton(
                    text = "Files",
                    icon = Icons.Outlined.Add,
                    onClick = { filePicker.launch(arrayOf("*/*")) },
                    modifier = Modifier.weight(1f).testTag("pick_files_button"),
                )
                ShareAnySecondaryButton(
                    text = "Media",
                    icon = Icons.Outlined.PhotoLibrary,
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    modifier = Modifier.weight(1f).testTag("pick_media_button"),
                )
                ShareAnySecondaryButton(
                    text = "Folder",
                    icon = Icons.Outlined.CreateNewFolder,
                    onClick = { folderPicker.launch(null) },
                    modifier = Modifier.weight(1f).testTag("pick_folder_button"),
                )
            }
        }

        // Selected file queue
        item {
            SectionHeader(
                title = "Queue (${selectedFiles.size} · ${FormatUtils.formatBytes(totalBytes)})",
                trailing = if (selectedFiles.isNotEmpty()) {
                    {
                        IconButton(onClick = onClearFiles) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear queue", tint = colors.mutedText)
                        }
                    }
                } else null,
            )
        }

        if (selectedFiles.isEmpty()) {
            item {
                ShareAnyCard {
                    EmptyStateView(
                        icon = Icons.Outlined.Add,
                        title = "No files queued",
                        subtitle = "Select photos, videos, PDFs, APKs, ZIPs, documents, or a folder to begin.",
                    )
                }
            }
        } else {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    queueFilterLabels.forEachIndexed { idx, label ->
                        FilterChip(
                            selected = queueFilterIndex == idx,
                            onClick = { queueFilterIndex = idx },
                            label = { Text(label) },
                        )
                    }
                }
            }
            items(filteredQueue, key = { it.id }) { file ->
                ShareAnyCard(
                    onClick = {
                        previewTarget = PreviewTarget(
                            name = file.name,
                            sizeBytes = file.size,
                            mimeType = file.mimeType,
                            category = file.category,
                            sha256 = file.sha256,
                            contentUri = file.uri,
                        )
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.secondaryBg)
                                .border(1.dp, colors.border, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = iconForCategory(file.category),
                                contentDescription = null,
                                tint = if (colors.isDark) colors.primaryText else colors.accent,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                file.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val hashLabel = when {
                                file.hashing -> "Hashing SHA-256..."
                                file.sha256.isNotBlank() -> "SHA-256 ${file.sha256.take(10)}..."
                                else -> "Ready"
                            }
                            Text(
                                "${file.category.label} · ${FormatUtils.formatBytes(file.size)} · $hashLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onRemoveFile(file.id) }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove file", tint = colors.mutedText)
                        }
                    }
                }
            }
        }

        // Transfer Note & Target Devices (Send to Self / Multiple Devices)
        item {
            ShareAnyCard {
                SectionHeader("Note & Target Devices")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = transferNote,
                    onValueChange = { transferNote = it.take(300) },
                    label = { Text("Transfer note (optional)") },
                    placeholder = { Text("Shown on the receiver browser page") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("transfer_note_input"),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Target devices (Send to Self / Multiple)",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    availableTargets.forEach { target ->
                        val active = target in selectedTargets
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTargets = if (active) selectedTargets - target else selectedTargets + target
                            },
                            label = { Text(target, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        )
                    }
                }
                if (selectedTargets.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Multi-device link: all ${selectedTargets.size} selected device(s) can scan the QR or open the link simultaneously.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                    )
                }
            }
        }

        // Security & expiration options
        item {
            ShareAnyCard {
                SectionHeader("Session Security")
                Spacer(Modifier.height(10.dp))
                Text("Expiration", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15m", 60 to "1h", 360 to "6h", 1440 to "24h").forEach { (mins, label) ->
                        FilterChip(
                            selected = expiryMinutes == mins,
                            onClick = { expiryMinutes = mins },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Download limit", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1", 5 to "5", 10 to "10", 0 to "Unlimited").forEach { (lim, label) ->
                        FilterChip(
                            selected = downloadLimit == lim,
                            onClick = { downloadLimit = lim },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Passcode protection", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                    Switch(checked = passwordEnabled, onCheckedChange = { passwordEnabled = it })
                }
                if (passwordEnabled) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it.take(32) },
                        label = { Text("Session passcode") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (offlineMode) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow browser upload back", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                            Text("Receivers can also drop files to this device.", style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
                        }
                        Switch(checked = allowBrowserUpload, onCheckedChange = { allowBrowserUpload = it })
                    }
                }
            }
        }

        // Start / Stop Transfer Controls
        if (offlineMode) {
            item {
                if (!serverState.running) {
                    ShareAnyPrimaryButton(
                        text = "Start Local Wi-Fi Transfer (No Internet)",
                        onClick = {
                            onStartOffline(
                                expiryMinutes,
                                downloadLimit,
                                if (passwordEnabled) passcode else "",
                                allowBrowserUpload,
                                transferNote.trim(),
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("start_offline_server_button"),
                    )
                } else {
                    ShareAnyDangerButton(
                        text = "Stop Local Server",
                        icon = Icons.Outlined.Stop,
                        onClick = onStopOffline,
                        modifier = Modifier.fillMaxWidth().testTag("stop_offline_server_button"),
                    )
                }
            }

            if (serverState.running && serverState.primaryUrl.isNotBlank()) {
                item {
                    val codeSuffix = if (serverState.quickCode.isNotBlank()) " · Code ${serverState.quickCode}" else ""
                    QrCodeCard(
                        url = serverState.primaryUrl,
                        title = "Scan with any phone or open in browser",
                        subtitle = "${serverState.primaryLabel} · Port ${serverState.port}$codeSuffix",
                        onCopied = onCopiedNotice,
                    )
                }
            }

            if (serverState.activeTransfers.isNotEmpty()) {
                item { SectionHeader("Live Multi-Device Transfers") }
                items(serverState.activeTransfers, key = { it.id }) { tx ->
                    val pct = if (tx.totalBytes > 0L) (tx.bytesTransferred.toFloat() / tx.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    ShareAnyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${tx.peerLabel} · ${if (tx.direction == "OUT") "Sending" else "Receiving"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                )
                            }
                            StatusPill(
                                tx.status,
                                when (tx.status) {
                                    "Completed" -> colors.statusSuccess
                                    "Failed", "Cancelled" -> colors.statusError
                                    else -> colors.statusActive
                                },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        TransferProgressBar(progress = pct)
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${(pct * 100).toInt()}% · ${FormatUtils.formatSpeed(tx.speedBytesPerSec)} · ${FormatUtils.formatEta(tx.totalBytes - tx.bytesTransferred, tx.speedBytesPerSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText,
                            )
                            if (tx.status == "Transferring") {
                                IconButton(onClick = { onCancelOfflineTransfer(tx.id) }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Cancel transfer", tint = colors.statusError)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                ShareAnyCard {
                    SectionHeader("Online Transfer Endpoint")
                    Spacer(Modifier.height(8.dp))
                    if (settings.onlineEndpointUrl.isBlank()) {
                        Text(
                            text = "Internet-wide uploads require an HTTPS SHARE ANY Web Receiver / S3-compatible endpoint (large files are never stored inside the database).",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        ShareAnySecondaryButton(
                            text = "Configure HTTPS endpoint in Settings",
                            onClick = onOpenSettings,
                        )
                    } else {
                        Text(
                            text = settings.onlineEndpointUrl,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primaryText,
                        )
                        Spacer(Modifier.height(10.dp))
                        ShareAnyPrimaryButton(
                            text = "Upload & Generate Share Link (Internet)",
                            enabled = selectedFiles.isNotEmpty(),
                            onClick = {
                                onUploadOnline(
                                    expiryMinutes,
                                    downloadLimit,
                                    if (passwordEnabled) passcode else "",
                                    transferNote.trim(),
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("upload_online_button"),
                        )
                    }
                }
            }

            if (onlineJob != null && onlineJob.direction == "UPLOAD") {
                item {
                    val pct = if (onlineJob.totalBytes > 0L) (onlineJob.bytesTransferred.toFloat() / onlineJob.totalBytes).coerceIn(0f, 1f) else 0f
                    ShareAnyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(onlineJob.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                            StatusPill(onlineJob.status, if (onlineJob.status == "Completed") colors.statusSuccess else colors.statusActive)
                        }
                        Spacer(Modifier.height(8.dp))
                        TransferProgressBar(pct)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${(pct * 100).toInt()}% · ${FormatUtils.formatSpeed(onlineJob.speedBytesPerSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText,
                        )
                        if (onlineJob.status == "Transferring") {
                            Spacer(Modifier.height(8.dp))
                            ShareAnyDangerButton(text = "Cancel upload", onClick = onCancelOnline)
                        }
                    }
                    if (onlineJob.status == "Completed" && onlineJob.shareUrl.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        QrCodeCard(
                            url = onlineJob.shareUrl,
                            title = "Online Download Link Ready",
                            subtitle = "Works from any browser on the internet (no app needed)",
                            onCopied = onCopiedNotice,
                        )
                    }
                }
            }
        }

        // Schedule Transfer (in-app ticker with honest background note)
        item {
            ShareAnyCard {
                SectionHeader("Schedule Transfer")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Queue this transfer to start automatically later. Keep SHARE ANY open so the in-app scheduler can trigger.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(15 to "In 15m", 60 to "In 1h", 180 to "In 3h").forEach { (mins, label) ->
                        ShareAnySecondaryButton(
                            text = label,
                            icon = Icons.Outlined.Schedule,
                            enabled = selectedFiles.isNotEmpty(),
                            onClick = {
                                onScheduleQueue(
                                    mins,
                                    if (offlineMode) "OFFLINE" else "ONLINE",
                                    expiryMinutes,
                                    downloadLimit,
                                    if (passwordEnabled) passcode else "",
                                    transferNote.trim(),
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                val activeScheduled = scheduledTransfers.filter { it.status == "Scheduled" }
                if (activeScheduled.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    activeScheduled.forEach { sc ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sc.title, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${sc.mode} · ${FormatUtils.formatTimestamp(sc.scheduledAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                )
                            }
                            ShareAnyDangerButton(
                                text = "Cancel",
                                onClick = { onCancelScheduled(sc.id) },
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    previewTarget?.let { target ->
        FilePreviewSheet(
            target = target,
            onDismiss = { previewTarget = null },
            onStatusNotice = onStatusNotice,
        )
    }
}
