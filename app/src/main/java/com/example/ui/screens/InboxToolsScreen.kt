package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.core.ReceiverApprovalRule
import com.example.data.FileCategory
import com.example.data.InboxItem
import com.example.data.WatchFolderRule
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FilePreviewSheet
import com.example.ui.components.PreviewTarget
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShareAnyTokens

/**
 * Unified workspace for:
 *  - Shared Inbox (multi-sender quarantine + approval rules)
 *  - Folder Watch (SAF persisted folder monitoring, opt-in auto-queue)
 *  - Smart Archive Manager (streaming ZIP bundle & safe extraction)
 */
@Composable
fun InboxToolsScreen(
    initialTab: Int,
    approvalRule: ReceiverApprovalRule,
    inboxItems: List<InboxItem>,
    watchFolders: List<WatchFolderRule>,
    queuedCount: Int,
    archiveStatus: String?,
    onApproveInbox: (String) -> Unit,
    onRejectInbox: (String) -> Unit,
    onAddWatchFolder: (Uri) -> Unit,
    onScanWatchFolder: (String) -> Unit,
    onToggleWatchFolderAuto: (String, Boolean) -> Unit,
    onRemoveWatchFolder: (String) -> Unit,
    onCreateArchiveFromQueue: () -> Unit,
    onExtractArchiveUri: (Uri, String) -> Unit,
    onOpenSettings: () -> Unit,
    onStatusNotice: (String) -> Unit,
) {
    val colors = ShareAnyTokens.colors
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var previewTarget by remember { mutableStateOf<PreviewTarget?>(null) }

    val watchPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) onAddWatchFolder(uri)
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "archive.zip"
            onExtractArchiveUri(uri, name)
        }
    }

    val pendingCount = inboxItems.count { it.status == "Pending" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Inbox & Tools", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                if (pendingCount > 0) {
                    StatusPill("$pendingCount pending", colors.statusActive)
                }
            }
            Text(
                text = "Approve incoming files, monitor watched folders, and bundle or extract ZIP archives safely.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
            )
            Spacer(Modifier.height(12.dp))
            ShareAnySegmentedTabs(
                tabs = listOf("Shared Inbox", "Folder Watch", "Archives"),
                selectedIndex = activeTab,
                onSelect = { activeTab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (activeTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    ShareAnyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Approval Rule: ${approvalRule.label}", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(approvalRule.description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                            Spacer(Modifier.width(8.dp))
                            ShareAnySecondaryButton(
                                text = "Edit",
                                onClick = onOpenSettings,
                            )
                        }
                    }
                }

                if (inboxItems.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.Inbox,
                                title = "Shared Inbox is clear",
                                subtitle = "Incoming files from unknown senders or your Public Upload Dropzone wait here until approved.",
                            )
                        }
                    }
                } else {
                    items(inboxItems, key = { it.id }) { item ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${item.senderLabel} · ${FormatUtils.formatBytes(item.fileSize)} · ${item.sourceRoute}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                StatusPill(
                                    item.status,
                                    when (item.status) {
                                        "Approved" -> colors.statusSuccess
                                        "Rejected" -> colors.statusError
                                        else -> colors.statusActive
                                    },
                                    showDot = item.status == "Pending",
                                )
                            }
                            if (item.sha256.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "SHA-256 ${item.sha256.take(18)}...",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = colors.mutedText,
                                )
                            }
                            if (item.status == "Pending") {
                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ShareAnyPrimaryButton(
                                        text = "Accept",
                                        icon = Icons.Outlined.Check,
                                        onClick = { onApproveInbox(item.id) },
                                        modifier = Modifier.weight(1f).testTag("inbox_accept_${item.id}"),
                                    )
                                    ShareAnySecondaryButton(
                                        text = "Preview",
                                        icon = Icons.Outlined.Visibility,
                                        onClick = {
                                            previewTarget = PreviewTarget(
                                                name = item.fileName,
                                                sizeBytes = item.fileSize,
                                                mimeType = item.mimeType,
                                                category = FileCategory.entries.firstOrNull { it.name == item.category } ?: FileCategory.OTHER,
                                                sha256 = item.sha256,
                                                localPath = item.quarantinePath,
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    ShareAnyDangerButton(
                                        text = "Reject",
                                        icon = Icons.Outlined.Close,
                                        onClick = { onRejectInbox(item.id) },
                                        modifier = Modifier.weight(1f).testTag("inbox_reject_${item.id}"),
                                    )
                                }
                            }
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
                item {
                    ShareAnyCard {
                        SectionHeader("Folder Watch (Opt-In)")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Select a folder using Android's system picker (no broad storage permission needed). Auto-queue only runs while SHARE ANY is open.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(12.dp))
                        ShareAnyPrimaryButton(
                            text = "Add Watched Folder",
                            icon = Icons.Outlined.CreateNewFolder,
                            onClick = { watchPicker.launch(null) },
                            modifier = Modifier.fillMaxWidth().testTag("add_watch_folder_button"),
                        )
                    }
                }

                if (watchFolders.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.CreateNewFolder,
                                title = "No folders watched",
                                subtitle = "Add a folder to detect new files and stage them for quick sharing.",
                            )
                        }
                    }
                } else {
                    items(watchFolders, key = { it.id }) { rule ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rule.label, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                    Text(
                                        "Seen ${rule.seenSignatures.size} file(s) · Last scan: ${if (rule.lastScanMillis > 0L) FormatUtils.formatTimestamp(rule.lastScanMillis) else "Pending"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.mutedText,
                                    )
                                }
                                IconButton(onClick = { onScanWatchFolder(rule.id) }) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Scan folder now", tint = colors.secondaryText)
                                }
                                IconButton(onClick = { onRemoveWatchFolder(rule.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove watch rule", tint = colors.mutedText)
                                }
                            }
                            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text("Auto-queue & start session", style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
                                    Text("Explicit consent: automatically prepares newly added files while open.", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                                }
                                Switch(
                                    checked = rule.autoTransfer,
                                    onCheckedChange = { onToggleWatchFolderAuto(rule.id, it) },
                                )
                            }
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
                        SectionHeader("Create ZIP Bundle")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Compress your currently queued files ($queuedCount item${if (queuedCount == 1) "" else "s"}) into a single SHA-256 verified ZIP archive for faster multi-file transfer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(12.dp))
                        ShareAnyPrimaryButton(
                            text = "Bundle Queue into ZIP",
                            icon = Icons.Outlined.FolderZip,
                            onClick = onCreateArchiveFromQueue,
                            enabled = queuedCount > 0,
                            modifier = Modifier.fillMaxWidth().testTag("create_zip_button"),
                        )
                    }
                }

                item {
                    ShareAnyCard {
                        SectionHeader("Extract Archive Safely")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Inspect and extract ZIP files into Downloads/ShareAny/Archives/ with strict path-traversal checks and a 512 MB expansion cap.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(12.dp))
                        ShareAnySecondaryButton(
                            text = "Choose ZIP to Extract",
                            icon = Icons.Outlined.Archive,
                            onClick = { zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed")) },
                            modifier = Modifier.fillMaxWidth().testTag("extract_zip_button"),
                        )
                    }
                }

                if (!archiveStatus.isNullOrBlank()) {
                    item {
                        ShareAnyCard {
                            Text("Archive Status", style = MaterialTheme.typography.labelMedium, color = colors.mutedText)
                            Spacer(Modifier.height(4.dp))
                            Text(archiveStatus, style = MaterialTheme.typography.bodySmall, color = colors.primaryText)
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
            onStatusNotice = onStatusNotice,
        )
    }
}
