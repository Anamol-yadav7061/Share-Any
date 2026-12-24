package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.transfer.online.ActiveTransferJob
import com.example.ui.components.EmptyStateView
import com.example.ui.components.NeutralMetricTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyCircularProgress
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyIconButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBar
import com.example.ui.theme.ShareAnyTokens

/**
 * Dedicated Transfer Progress view showcasing a precision circular gauge,
 * live throughput metrics, and cancel controls across offline LAN and online jobs.
 */
@Composable
fun TransferProgressScreen(
    serverState: OfflineServerSnapshot,
    onlineJob: ActiveTransferJob?,
    onCancelOfflineTransfer: (String) -> Unit,
    onCancelOnlineJob: () -> Unit,
    onOpenSend: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    val primaryOffline = serverState.activeTransfers.firstOrNull()
    val hasActive = onlineJob != null || primaryOffline != null

    val ringFraction = when {
        onlineJob != null && onlineJob.totalBytes > 0L ->
            (onlineJob.bytesTransferred.toFloat() / onlineJob.totalBytes.toFloat()).coerceIn(0f, 1f)
        primaryOffline != null && primaryOffline.totalBytes > 0L ->
            (primaryOffline.bytesTransferred.toFloat() / primaryOffline.totalBytes.toFloat()).coerceIn(0f, 1f)
        else -> 0f
    }
    val pctLabel = "${(ringFraction * 100f).toInt()}%"
    val fileName = onlineJob?.fileName ?: primaryOffline?.fileName ?: "No active transfer"
    val speedLabel = when {
        onlineJob != null -> "${FormatUtils.formatBytes(onlineJob.speedBytesPerSec.toLong())}/s"
        primaryOffline != null -> "${FormatUtils.formatBytes(primaryOffline.speedBytesPerSec.toLong())}/s"
        else -> "0 B/s"
    }
    val doneLabel = when {
        onlineJob != null -> "${FormatUtils.formatBytes(onlineJob.bytesTransferred)} / ${FormatUtils.formatBytes(onlineJob.totalBytes)}"
        primaryOffline != null -> "${FormatUtils.formatBytes(primaryOffline.bytesTransferred)} / ${FormatUtils.formatBytes(primaryOffline.totalBytes)}"
        else -> "Idle"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShareAnyIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    outlined = true,
                    onClick = onBack,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Transfer Progress", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                    Text("Real-time streaming telemetry & controls", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
            }
        }

        if (!hasActive) {
            item {
                ShareAnyCard {
                    EmptyStateView(
                        icon = Icons.Outlined.SwapVert,
                        title = "No transfers running",
                        subtitle = "Start sending or receiving a file to monitor live circular progress, speed, and peer transfer controls.",
                    )
                    Spacer(Modifier.height(8.dp))
                    ShareAnyPrimaryButton(
                        text = "Send Files",
                        onClick = onOpenSend,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        } else {
            item {
                ShareAnyCard {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StatusPill(
                            label = if (onlineJob != null) onlineJob.status else primaryOffline?.status ?: "Active",
                            toneColor = colors.statusSuccess,
                        )
                        Spacer(Modifier.height(14.dp))
                        ShareAnyCircularProgress(
                            progress = ringFraction,
                            primaryLabel = pctLabel,
                            secondaryLabel = speedLabel,
                            size = 186.dp,
                            strokeWidth = 12.dp,
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = fileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = doneLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NeutralMetricTile("Speed", speedLabel, Modifier.weight(1f))
                            NeutralMetricTile("Active Peers", "${serverState.connectedPeers.size.coerceAtLeast(1)}", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(14.dp))
                        ShareAnyDangerButton(
                            text = "Cancel Transfer",
                            icon = Icons.Outlined.Close,
                            onClick = {
                                if (onlineJob != null) onCancelOnlineJob()
                                else if (primaryOffline != null) onCancelOfflineTransfer(primaryOffline.id)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (serverState.activeTransfers.size > 1) {
                item { SectionHeader("All Active Streams (${serverState.activeTransfers.size})") }
                items(serverState.activeTransfers, key = { it.id }) { tx ->
                    val frac = if (tx.totalBytes > 0L) (tx.bytesTransferred.toFloat() / tx.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                    ShareAnyCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(tx.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${(frac * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                            }
                            TransferProgressBar(progress = frac)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${tx.peerLabel} · ${FormatUtils.formatBytes(tx.speedBytesPerSec.toLong())}/s",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                )
                                ShareAnyDangerButton(text = "Stop", onClick = { onCancelOfflineTransfer(tx.id) })
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
