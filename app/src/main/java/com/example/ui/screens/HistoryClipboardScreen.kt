package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AdvancedHistoryQuery
import com.example.core.FormatUtils
import com.example.core.HistoryDateWindow
import com.example.core.HistorySizeBracket
import com.example.core.HistorySortOrder
import com.example.core.TransferTelemetryAnalyzer
import com.example.data.ClipboardItem
import com.example.data.FileCategory
import com.example.data.TransferRecord
import com.example.data.TransferStatus
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FilePreviewSheet
import com.example.ui.components.PreviewTarget
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.iconForCategory
import com.example.ui.theme.ShareAnyTokens
import com.example.ui.viewmodel.StreamUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryClipboardScreen(
    initialTab: Int,
    transfersState: StreamUiState<List<TransferRecord>>,
    clipsState: StreamUiState<List<ClipboardItem>>,
    lanClipboardSyncEnabled: Boolean,
    onToggleLanClipboardSync: (Boolean) -> Unit,
    onToggleTransferFavorite: (TransferRecord) -> Unit,
    onDeleteTransfer: (String) -> Unit,
    onAddClip: (title: String, content: String) -> Unit,
    onToggleClipFavorite: (ClipboardItem) -> Unit,
    onDeleteClip: (String) -> Unit,
    onCopiedNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var query by remember { mutableStateOf(AdvancedHistoryQuery()) }
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var clipTitle by remember { mutableStateOf("") }
    var clipContent by remember { mutableStateOf("") }
    var previewTarget by remember { mutableStateOf<PreviewTarget?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Activity", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
            Spacer(Modifier.height(10.dp))
            ShareAnySegmentedTabs(
                tabs = listOf("Transfers", "Universal Clipboard"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (activeTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    OutlinedTextField(
                        value = query.text,
                        onValueChange = { query = query.copy(text = it) },
                        label = { Text("Search file name, peer, mode, or SHA-256") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("history_search_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("ALL" to "All", "SENT" to "Sent", "RECEIVED" to "Received", "FAVORITES" to "Favorites").forEach { (code, label) ->
                                FilterChip(
                                    selected = query.direction == code,
                                    onClick = { query = query.copy(direction = code) },
                                    label = { Text(label) },
                                )
                            }
                            listOf("OFFLINE" to "Offline", "ONLINE" to "Online").forEach { (code, label) ->
                                val active = query.mode == code
                                FilterChip(
                                    selected = active,
                                    onClick = { query = query.copy(mode = if (active) "ALL" else code) },
                                    label = { Text(label) },
                                )
                            }
                        }
                        IconButton(
                            onClick = { showAdvancedFilters = !showAdvancedFilters },
                            modifier = Modifier.testTag("toggle_advanced_filters"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FilterList,
                                contentDescription = "Toggle advanced filters",
                                tint = if (showAdvancedFilters) colors.primaryText else colors.secondaryText,
                            )
                        }
                    }

                    if (showAdvancedFilters) {
                        Spacer(Modifier.height(8.dp))
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Advanced Filters", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                ShareAnyGhostButton(
                                    text = "Reset",
                                    onClick = { query = AdvancedHistoryQuery() },
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("Category", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = query.category == null,
                                    onClick = { query = query.copy(category = null) },
                                    label = { Text("Any") },
                                )
                                FileCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = query.category == cat,
                                        onClick = { query = query.copy(category = if (query.category == cat) null else cat) },
                                        label = { Text(cat.label) },
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                            Text("Status", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = query.status == null,
                                    onClick = { query = query.copy(status = null) },
                                    label = { Text("Any") },
                                )
                                listOf(TransferStatus.COMPLETED, TransferStatus.FAILED, TransferStatus.CANCELLED).forEach { st ->
                                    FilterChip(
                                        selected = query.status == st,
                                        onClick = { query = query.copy(status = if (query.status == st) null else st) },
                                        label = { Text(st.label) },
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                            Text("Date window", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HistoryDateWindow.entries.forEach { w ->
                                    FilterChip(
                                        selected = query.dateWindow == w,
                                        onClick = { query = query.copy(dateWindow = w) },
                                        label = { Text(w.label) },
                                    )
                                }
                            }
                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                            Text("File size & sort", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HistorySizeBracket.entries.forEach { sb ->
                                    FilterChip(
                                        selected = query.sizeBracket == sb,
                                        onClick = { query = query.copy(sizeBracket = sb) },
                                        label = { Text(sb.label) },
                                    )
                                }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                HistorySortOrder.entries.forEach { so ->
                                    FilterChip(
                                        selected = query.sortOrder == so,
                                        onClick = { query = query.copy(sortOrder = so) },
                                        label = { Text("Sort: ${so.label}") },
                                    )
                                }
                            }
                        }
                    }
                }

                when (transfersState) {
                    is StreamUiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        }
                    }
                    is StreamUiState.Error -> item {
                        ShareAnyCard {
                            Text(transfersState.message, style = MaterialTheme.typography.bodySmall, color = colors.statusError)
                        }
                    }
                    is StreamUiState.Success -> {
                        val filtered = TransferTelemetryAnalyzer.filterAndSortHistory(transfersState.data, query)
                        if (filtered.isEmpty()) {
                            item {
                                ShareAnyCard {
                                    EmptyStateView(
                                        icon = Icons.Outlined.History,
                                        title = "No matching transfers",
                                        subtitle = "Adjust your search or filters to view completed offline and online transfers.",
                                    )
                                }
                            }
                        } else {
                            items(filtered, key = { it.id }) { tx ->
                                ShareAnyCard(
                                    onClick = {
                                        previewTarget = PreviewTarget(
                                            name = tx.fileName,
                                            sizeBytes = tx.fileSize,
                                            mimeType = tx.mimeType,
                                            category = tx.parsedCategory,
                                            sha256 = tx.sha256,
                                            localPath = tx.localPath,
                                        )
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = iconForCategory(tx.parsedCategory),
                                            contentDescription = null,
                                            tint = colors.secondaryText,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                tx.fileName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val ts = tx.createdAt?.toDate()?.time ?: 0L
                                            Text(
                                                "${tx.parsedDirection.label} · ${tx.parsedMode.label} · ${FormatUtils.formatBytes(tx.fileSize)} · ${FormatUtils.formatTimestamp(ts)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (tx.sha256.isNotBlank()) {
                                                Text(
                                                    "SHA-256 ${tx.sha256.take(16)}...",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                    color = colors.mutedText,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onToggleTransferFavorite(tx) }) {
                                            Icon(
                                                imageVector = if (tx.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                contentDescription = "Favorite transfer",
                                                tint = if (tx.favorite) colors.primaryText else colors.mutedText,
                                            )
                                        }
                                        IconButton(onClick = { onDeleteTransfer(tx.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete record", tint = colors.mutedText)
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        StatusPill(
                                            tx.parsedStatus.label,
                                            if (tx.parsedStatus.name == "COMPLETED") colors.statusSuccess else colors.statusError,
                                        )
                                        if (tx.avgSpeedBytesPerSec > 0.0) {
                                            StatusPill(FormatUtils.formatSpeed(tx.avgSpeedBytesPerSec), colors.mutedText, showDot = false)
                                        }
                                        if (tx.transportLabel.isNotBlank()) {
                                            StatusPill(tx.transportLabel, colors.mutedText, showDot = false)
                                        }
                                        if (tx.peerDeviceName.isNotBlank()) {
                                            StatusPill(tx.peerDeviceName, colors.mutedText, showDot = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    ShareAnyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text("Universal LAN Clipboard Sync", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(
                                    "Allow connected browsers on your active local Wi-Fi session to push and copy text bidirectionally.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                            }
                            Switch(
                                checked = lanClipboardSyncEnabled,
                                onCheckedChange = onToggleLanClipboardSync,
                                modifier = Modifier.testTag("lan_clipboard_sync_switch"),
                            )
                        }
                    }
                }

                item {
                    ShareAnyCard {
                        SectionHeader("Share Text, Link, or Note")
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = clipTitle,
                            onValueChange = { clipTitle = it.take(120) },
                            label = { Text("Label (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = clipContent,
                            onValueChange = { clipContent = it.take(10000) },
                            label = { Text("Paste text, URL, or short note") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth().testTag("clipboard_content_input"),
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ShareAnySecondaryButton(
                                text = "Paste Local",
                                icon = Icons.Outlined.ContentPaste,
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val txt = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                    if (txt.isNotBlank()) clipContent = txt.take(10000)
                                    else onCopiedNotice("Device clipboard is empty.")
                                },
                                modifier = Modifier.weight(1f),
                            )
                            ShareAnyPrimaryButton(
                                text = "Share to Devices",
                                icon = Icons.Outlined.Send,
                                enabled = clipContent.isNotBlank(),
                                onClick = {
                                    onAddClip(clipTitle, clipContent)
                                    clipTitle = ""
                                    clipContent = ""
                                },
                                modifier = Modifier.weight(1.3f).testTag("share_clipboard_button"),
                            )
                        }
                    }
                }

                when (clipsState) {
                    is StreamUiState.Loading -> item {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        }
                    }
                    is StreamUiState.Error -> item {
                        ShareAnyCard {
                            Text(clipsState.message, style = MaterialTheme.typography.bodySmall, color = colors.statusError)
                        }
                    }
                    is StreamUiState.Success -> {
                        if (clipsState.data.isEmpty()) {
                            item {
                                ShareAnyCard {
                                    EmptyStateView(
                                        icon = Icons.Outlined.ContentPaste,
                                        title = "Clipboard is empty",
                                        subtitle = "Shared texts and links appear here and on your active browser receiver page.",
                                    )
                                }
                            }
                        } else {
                            items(clipsState.data, key = { it.id }) { clip ->
                                ShareAnyCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            StatusPill(clip.parsedKind.label, colors.mutedText, showDot = false)
                                            if (clip.title.isNotBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(clip.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                        Row {
                                            IconButton(onClick = { onToggleClipFavorite(clip) }) {
                                                Icon(
                                                    if (clip.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                                    contentDescription = "Favorite clip",
                                                    tint = if (clip.favorite) colors.primaryText else colors.mutedText,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                    cm?.setPrimaryClip(ClipData.newPlainText("SHARE ANY", clip.content))
                                                    onCopiedNotice("Copied to device clipboard.")
                                                },
                                            ) {
                                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy text", tint = colors.secondaryText)
                                            }
                                            IconButton(onClick = { onDeleteClip(clip.id) }) {
                                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete clip", tint = colors.mutedText)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = clip.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.primaryText,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
            }
        }
    }

    previewTarget?.let { target ->
        FilePreviewSheet(
            target = target,
            onDismiss = { previewTarget = null },
            onStatusNotice = onCopiedNotice,
        )
    }
}
