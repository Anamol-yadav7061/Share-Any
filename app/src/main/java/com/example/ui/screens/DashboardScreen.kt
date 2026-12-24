package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.core.LocalSettings
import com.example.core.NetworkRecommendation
import com.example.core.NetworkUsageReport
import com.example.core.StorageStatus
import com.example.data.TransferRecord
import com.example.transfer.offline.DiscoveredDevice
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.transfer.online.ActiveTransferJob
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyBrandMark
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyCircularProgress
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyHeroArtwork
import com.example.ui.components.ShareAnyIconButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnyRadarRing
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TransferProgressBar
import com.example.ui.components.iconForCategory
import com.example.ui.theme.ShareAnyTokens
import com.example.ui.viewmodel.StreamUiState
import com.example.ui.viewmodel.TransferAnalyticsSummary

@Composable
fun DashboardScreen(
    settings: LocalSettings,
    serverState: OfflineServerSnapshot,
    onlineJob: ActiveTransferJob?,
    localAddresses: List<FormatUtils.LocalNetworkAddress>,
    networkRecommendation: NetworkRecommendation,
    storageStatus: StorageStatus,
    analytics: TransferAnalyticsSummary,
    usageReport: NetworkUsageReport,
    nsdDevices: List<DiscoveredDevice>,
    transfersState: StreamUiState<List<TransferRecord>>,
    queuedCount: Int,
    pendingInboxCount: Int,
    unreadNotificationCount: Int,
    pairingPin: String,
    isGuestMode: Boolean,
    onToggleQuickTheme: () -> Unit,
    onNavigateSend: (Boolean) -> Unit,
    onNavigateReceive: () -> Unit,
    onNavigateDevices: () -> Unit,
    onNavigateQrConnect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onNavigateApps: () -> Unit,
    onNavigateClipboard: () -> Unit,
    onNavigateInbox: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateProgress: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigatePrivacy: () -> Unit,
    onNavigateSettings: () -> Unit,
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ShareAnyTokens.colors.mainBg),
    ) {
        val isWide = maxWidth >= 820.dp
        if (isWide) {
            DesktopDashboardLayout(
                settings = settings,
                serverState = serverState,
                onlineJob = onlineJob,
                storageStatus = storageStatus,
                analytics = analytics,
                usageReport = usageReport,
                nsdDevices = nsdDevices,
                transfersState = transfersState,
                pendingInboxCount = pendingInboxCount,
                unreadNotificationCount = unreadNotificationCount,
                isGuestMode = isGuestMode,
                onToggleQuickTheme = onToggleQuickTheme,
                onNavigateSend = onNavigateSend,
                onNavigateReceive = onNavigateReceive,
                onNavigateDevices = onNavigateDevices,
                onNavigateQrConnect = onNavigateQrConnect,
                onNavigateApps = onNavigateApps,
                onNavigateInbox = onNavigateInbox,
                onNavigateHistory = onNavigateHistory,
                onNavigateProgress = onNavigateProgress,
                onNavigateNotifications = onNavigateNotifications,
                onNavigateReports = onNavigateReports,
                onNavigateSettings = onNavigateSettings,
            )
        } else {
            MobileDashboardLayout(
                settings = settings,
                serverState = serverState,
                onlineJob = onlineJob,
                localAddresses = localAddresses,
                networkRecommendation = networkRecommendation,
                storageStatus = storageStatus,
                analytics = analytics,
                nsdDevices = nsdDevices,
                transfersState = transfersState,
                queuedCount = queuedCount,
                pendingInboxCount = pendingInboxCount,
                unreadNotificationCount = unreadNotificationCount,
                pairingPin = pairingPin,
                isGuestMode = isGuestMode,
                onToggleQuickTheme = onToggleQuickTheme,
                onNavigateSend = onNavigateSend,
                onNavigateReceive = onNavigateReceive,
                onNavigateDevices = onNavigateDevices,
                onNavigateQrConnect = onNavigateQrConnect,
                onOpenQrScanner = onOpenQrScanner,
                onNavigateApps = onNavigateApps,
                onNavigateClipboard = onNavigateClipboard,
                onNavigateInbox = onNavigateInbox,
                onNavigateHistory = onNavigateHistory,
                onNavigateProgress = onNavigateProgress,
                onNavigateNotifications = onNavigateNotifications,
                onNavigateSettings = onNavigateSettings,
            )
        }
    }
}

@Composable
private fun DesktopDashboardLayout(
    settings: LocalSettings,
    serverState: OfflineServerSnapshot,
    onlineJob: ActiveTransferJob?,
    storageStatus: StorageStatus,
    analytics: TransferAnalyticsSummary,
    usageReport: NetworkUsageReport,
    nsdDevices: List<DiscoveredDevice>,
    transfersState: StreamUiState<List<TransferRecord>>,
    pendingInboxCount: Int,
    unreadNotificationCount: Int,
    isGuestMode: Boolean,
    onToggleQuickTheme: () -> Unit,
    onNavigateSend: (Boolean) -> Unit,
    onNavigateReceive: () -> Unit,
    onNavigateDevices: () -> Unit,
    onNavigateQrConnect: () -> Unit,
    onNavigateApps: () -> Unit,
    onNavigateInbox: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateProgress: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateReports: () -> Unit,
    onNavigateSettings: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    val recentTransfers = (transfersState as? StreamUiState.Success)?.data?.take(5).orEmpty()
    val allPeers = serverState.connectedPeers.map { it to "Browser · Online" } +
        nsdDevices.map { it.displayName to "${it.source} · Ready" }
    val totalStorage = storageStatus.totalBytes.coerceAtLeast(1L)
    val usedStorage = (totalStorage - storageStatus.freeBytes).coerceAtLeast(0L)
    val usedFraction = (usedStorage.toFloat() / totalStorage.toFloat()).coerceIn(0f, 1f)
    val usedPct = (usedFraction * 100f).toInt()
    val hasActiveTransfer = onlineJob != null || serverState.activeTransfers.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Utility Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = settings.deviceName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.primaryText,
                    )
                    Text(
                        text = if (serverState.running) "Local server live · ${serverState.primaryUrl}" else "Ready to transfer files across any device",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        label = if (isGuestMode) "Guest Mode" else "Synced",
                        toneColor = if (isGuestMode) colors.statusActive else colors.statusSuccess,
                    )
                    ShareAnyIconButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        outlined = true,
                        badgeCount = unreadNotificationCount + pendingInboxCount,
                        onClick = onNavigateNotifications,
                        modifier = Modifier.testTag("desktop_notifications_button"),
                    )
                    ShareAnyIconButton(
                        icon = if (colors.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Toggle Light/Dark theme",
                        outlined = true,
                        onClick = onToggleQuickTheme,
                        modifier = Modifier.testTag("desktop_theme_toggle"),
                    )
                    ShareAnyIconButton(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        outlined = true,
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("desktop_settings_button"),
                    )
                }
            }
        }

        // Main Two-Column Balanced Workspace (Hero + Actions + Recent | Your Devices + Storage + Quick Info)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // Left Primary Column (~67%)
                Column(
                    modifier = Modifier.weight(2.05f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Hero Banner Card (matches Reference Image 4 aesthetic)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.horizontalGradient(listOf(colors.heroStart, colors.heroEnd)))
                            .border(1.dp, colors.borderStrong, RoundedCornerShape(14.dp))
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(
                                    text = "Share Files\nAcross Devices",
                                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                                    color = colors.primaryText,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "Fast · Secure · Unlimited · No Receiver App Needed",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText,
                                )
                                Spacer(Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ShareAnyPrimaryButton(
                                        text = "Send Files",
                                        icon = Icons.AutoMirrored.Outlined.ArrowForward,
                                        onClick = { onNavigateSend(true) },
                                        modifier = Modifier.testTag("dashboard_send_button"),
                                    )
                                    ShareAnySecondaryButton(
                                        text = "Receive Files",
                                        icon = Icons.Outlined.Download,
                                        onClick = onNavigateReceive,
                                        modifier = Modifier.testTag("dashboard_receive_button"),
                                    )
                                }
                            }
                            Spacer(Modifier.width(16.dp))
                            ShareAnyHeroArtwork(
                                modifier = Modifier
                                    .width(210.dp)
                                    .height(140.dp),
                            )
                        }
                    }

                    // 4 Quick Action Cards (matches Reference Image 4 row)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DesktopActionTile(
                            title = "Scan QR",
                            subtitle = "Connect instantly",
                            icon = Icons.Outlined.QrCode2,
                            onClick = onNavigateQrConnect,
                            modifier = Modifier.weight(1f).testTag("quick_scan_qr"),
                        )
                        DesktopActionTile(
                            title = "Share Link",
                            subtitle = "Create a link",
                            icon = Icons.Outlined.Link,
                            onClick = { onNavigateSend(false) },
                            modifier = Modifier.weight(1f).testTag("dashboard_online_button"),
                        )
                        DesktopActionTile(
                            title = "APK / XAPK",
                            subtitle = "Share Android apps",
                            icon = Icons.Outlined.Android,
                            onClick = onNavigateApps,
                            modifier = Modifier.weight(1f).testTag("quick_apps_share"),
                        )
                        DesktopActionTile(
                            title = "Inbox",
                            subtitle = if (pendingInboxCount > 0) "$pendingInboxCount waiting" else "Approve incoming",
                            icon = Icons.Outlined.Inbox,
                            onClick = onNavigateInbox,
                            badgeCount = pendingInboxCount,
                            modifier = Modifier.weight(1f).testTag("quick_inbox"),
                        )
                    }

                    // Active Transfer Banner (if streaming right now)
                    if (hasActiveTransfer) {
                        val activeTx = serverState.activeTransfers.firstOrNull()
                        val frac = when {
                            onlineJob != null && onlineJob.totalBytes > 0L -> onlineJob.bytesTransferred.toFloat() / onlineJob.totalBytes.toFloat()
                            activeTx != null && activeTx.totalBytes > 0L -> activeTx.bytesTransferred.toFloat() / activeTx.totalBytes.toFloat()
                            else -> 0f
                        }.coerceIn(0f, 1f)
                        ShareAnyCard(onClick = onNavigateProgress) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = onlineJob?.fileName ?: activeTx?.fileName ?: "Active Transfer",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.primaryText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${(frac * 100f).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.secondaryText,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            TransferProgressBar(progress = frac)
                        }
                    }

                    // Recent Transfers List
                    ShareAnyCard {
                        SectionHeader(
                            title = "Recent Transfers",
                            trailing = {
                                ShareAnyGhostButton(
                                    text = "View All",
                                    icon = Icons.AutoMirrored.Outlined.ArrowForward,
                                    onClick = onNavigateHistory,
                                )
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        if (recentTransfers.isEmpty()) {
                            EmptyStateView(
                                icon = Icons.Outlined.Upload,
                                title = "No transfers yet",
                                subtitle = "Sent and received files will appear here with live status and SHA-256 verification.",
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                recentTransfers.forEach { tx ->
                                    TransferHistoryCompactRow(tx = tx, onClick = onNavigateHistory)
                                }
                            }
                        }
                    }
                }

                // Right Supporting Panel (~33%)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Your Devices Card
                    ShareAnyCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Computer, contentDescription = null, tint = colors.primaryText, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Your Devices", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
                            }
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (allPeers.isNotEmpty() || serverState.running) colors.statusSuccess else colors.mutedText),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        if (allPeers.isEmpty()) {
                            Text(
                                text = "No devices connected yet. Scan QR or open Receive to pair.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                allPeers.take(4).forEach { (name, meta) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (meta.contains("Browser", ignoreCase = true)) Icons.Outlined.Computer else Icons.Outlined.Smartphone,
                                            contentDescription = null,
                                            tint = if (colors.isDark) colors.secondaryText else colors.accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(meta, style = MaterialTheme.typography.labelSmall, color = colors.statusSuccess)
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        ShareAnySecondaryButton(
                            text = "${allPeers.size} Connected · Manage",
                            onClick = onNavigateDevices,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    // Storage Status Ring Card
                    ShareAnyCard {
                        SectionHeader("Storage Status")
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            ShareAnyCircularProgress(
                                progress = usedFraction,
                                primaryLabel = "$usedPct%",
                                secondaryLabel = "Used",
                                size = 94.dp,
                                strokeWidth = 8.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${FormatUtils.formatBytes(usedStorage)} / ${FormatUtils.formatBytes(totalStorage)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.primaryText,
                                )
                                Text(
                                    text = "${FormatUtils.formatBytes(storageStatus.freeBytes)} available",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedText,
                                )
                                ShareAnySecondaryButton(
                                    text = "Manage Storage",
                                    onClick = onNavigateSettings,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Quick Info Card
                    ShareAnyCard(onClick = onNavigateReports) {
                        SectionHeader("Quick Info")
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            QuickInfoRow(
                                icon = Icons.Outlined.Speed,
                                label = "Fastest Mode",
                                value = usageReport.fastestModeLabel.ifBlank { "Wi-Fi Ready" },
                            )
                            QuickInfoRow(
                                icon = Icons.Outlined.SwapVert,
                                label = "Total Transfers",
                                value = "${analytics.completedCount}",
                            )
                            QuickInfoRow(
                                icon = Icons.Outlined.CloudUpload,
                                label = "Data Shared",
                                value = FormatUtils.formatBytes(analytics.sentBytes + analytics.receivedBytes),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileDashboardLayout(
    settings: LocalSettings,
    serverState: OfflineServerSnapshot,
    onlineJob: ActiveTransferJob?,
    localAddresses: List<FormatUtils.LocalNetworkAddress>,
    networkRecommendation: NetworkRecommendation,
    storageStatus: StorageStatus,
    analytics: TransferAnalyticsSummary,
    nsdDevices: List<DiscoveredDevice>,
    transfersState: StreamUiState<List<TransferRecord>>,
    queuedCount: Int,
    pendingInboxCount: Int,
    unreadNotificationCount: Int,
    pairingPin: String,
    isGuestMode: Boolean,
    onToggleQuickTheme: () -> Unit,
    onNavigateSend: (Boolean) -> Unit,
    onNavigateReceive: () -> Unit,
    onNavigateDevices: () -> Unit,
    onNavigateQrConnect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onNavigateApps: () -> Unit,
    onNavigateClipboard: () -> Unit,
    onNavigateInbox: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateProgress: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateSettings: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    val recentTransfers = (transfersState as? StreamUiState.Success)?.data?.take(4).orEmpty()
    val primaryIp = localAddresses.firstOrNull()?.ip ?: "No LAN IP"
    val hasActiveTransfer = onlineJob != null || serverState.activeTransfers.isNotEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Mobile Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ShareAnyBrandMark()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShareAnyIconButton(
                        icon = Icons.Outlined.Notifications,
                        contentDescription = "Notifications",
                        badgeCount = unreadNotificationCount + pendingInboxCount,
                        onClick = onNavigateNotifications,
                        modifier = Modifier.testTag("dashboard_notifications_button"),
                    )
                    ShareAnyIconButton(
                        icon = if (colors.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = "Switch theme",
                        onClick = onToggleQuickTheme,
                        modifier = Modifier.testTag("dashboard_theme_toggle"),
                    )
                    ShareAnyIconButton(
                        icon = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("dashboard_settings_button"),
                    )
                }
            }
        }

        // Centered Radar Ring Hero ("Ready to Share" matching Reference Image 1 & 5)
        item {
            ShareAnyCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            label = if (isGuestMode) "Guest Mode" else "Synced",
                            toneColor = if (isGuestMode) colors.statusActive else colors.statusSuccess,
                        )
                        StatusPill(
                            label = if (serverState.running) "Code: $pairingPin" else primaryIp,
                            toneColor = if (serverState.running) colors.statusSuccess else colors.mutedText,
                            showDot = serverState.running,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    ShareAnyRadarRing(
                        title = if (serverState.running) "Live & Ready" else "Ready to Share",
                        subtitle = if (nsdDevices.isNotEmpty()) "${nsdDevices.size} nearby device(s)" else "Find nearby devices...",
                        active = serverState.running || nsdDevices.isNotEmpty(),
                        icon = Icons.Outlined.Wifi,
                        onClick = onNavigateDevices,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${networkRecommendation.connectionType} · ${FormatUtils.formatBytes(storageStatus.freeBytes)} free · $queuedCount queued",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Primary Full-Width Send & Receive CTAs
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ShareAnyPrimaryButton(
                    text = "Send Files",
                    icon = Icons.Outlined.Upload,
                    onClick = { onNavigateSend(true) },
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_send_button"),
                )
                ShareAnySecondaryButton(
                    text = "Receive Files",
                    icon = Icons.Outlined.Download,
                    onClick = onNavigateReceive,
                    modifier = Modifier.fillMaxWidth().testTag("dashboard_receive_button"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ShareAnySecondaryButton(
                        text = "QR Share",
                        icon = Icons.Outlined.QrCode2,
                        onClick = onNavigateQrConnect,
                        modifier = Modifier.weight(1f).testTag("quick_scan_qr"),
                    )
                    ShareAnySecondaryButton(
                        text = "Share Link",
                        icon = Icons.Outlined.Link,
                        onClick = { onNavigateSend(false) },
                        modifier = Modifier.weight(1f).testTag("dashboard_online_button"),
                    )
                }
            }
        }

        // Live Transfer Progress Card (if active)
        if (hasActiveTransfer) {
            item {
                val activeTx = serverState.activeTransfers.firstOrNull()
                val frac = when {
                    onlineJob != null && onlineJob.totalBytes > 0L -> onlineJob.bytesTransferred.toFloat() / onlineJob.totalBytes.toFloat()
                    activeTx != null && activeTx.totalBytes > 0L -> activeTx.bytesTransferred.toFloat() / activeTx.totalBytes.toFloat()
                    else -> 0f
                }.coerceIn(0f, 1f)
                ShareAnyCard(onClick = onNavigateProgress) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = onlineJob?.fileName ?: activeTx?.fileName ?: "Active Transfer",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text("${(frac * 100f).toInt()}%", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                    }
                    Spacer(Modifier.height(8.dp))
                    TransferProgressBar(progress = frac)
                }
            }
        }

        // Compact Tools Row (APK/XAPK, Scan QR, Clipboard, Inbox)
        item {
            SectionHeader("Tools")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MobileToolTile("Scan", Icons.Outlined.QrCodeScanner, onOpenQrScanner, 0, Modifier.weight(1f))
                MobileToolTile("Apps", Icons.Outlined.Android, onNavigateApps, 0, Modifier.weight(1f).testTag("quick_apps_share"))
                MobileToolTile("Clipboard", Icons.Outlined.Link, onNavigateClipboard, 0, Modifier.weight(1f).testTag("quick_clipboard"))
                MobileToolTile("Inbox", Icons.Outlined.Inbox, onNavigateInbox, pendingInboxCount, Modifier.weight(1f).testTag("quick_inbox"))
            }
        }

        // Recent Transfers
        item {
            SectionHeader(
                title = "Recent Transfers (${analytics.completedCount})",
                trailing = {
                    ShareAnyGhostButton(text = "View all", onClick = onNavigateHistory)
                },
            )
        }
        if (recentTransfers.isEmpty()) {
            item {
                ShareAnyCard {
                    EmptyStateView(
                        icon = Icons.Outlined.Upload,
                        title = "No transfers yet",
                        subtitle = "Your sent and received files appear here with SHA-256 verification status.",
                    )
                }
            }
        } else {
            items(recentTransfers, key = { it.id }) { tx ->
                ShareAnyCard(onClick = onNavigateHistory) {
                    TransferHistoryCompactRow(tx = tx, onClick = onNavigateHistory)
                }
            }
        }

        item { Spacer(Modifier.height(10.dp)) }
    }
}

@Composable
private fun DesktopActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    badgeCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (hovered) colors.elevatedBg else colors.cardBg)
            .border(1.dp, if (hovered) colors.borderStrong else colors.border, RoundedCornerShape(10.dp))
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .padding(14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (colors.isDark) colors.primaryText else colors.accent,
                    modifier = Modifier.size(20.dp),
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = null,
                    tint = colors.mutedText,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else "$badgeCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                )
            }
        }
    }
}

@Composable
private fun MobileToolTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    badgeCount: Int,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    Box(
        modifier = modifier
            .height(64.dp)
            .clip(ShareAnyButtonShape)
            .background(colors.cardBg)
            .border(1.dp, colors.border, ShareAnyButtonShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = if (colors.isDark) colors.primaryText else colors.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium), color = colors.secondaryText, maxLines = 1)
        }
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (badgeCount > 9) "9+" else "$badgeCount",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onAccent,
                )
            }
        }
    }
}

@Composable
private fun QuickInfoRow(icon: ImageVector, label: String, value: String) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = colors.mutedText, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
        }
        Text(value, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText)
    }
}

@Composable
private fun TransferHistoryCompactRow(tx: TransferRecord, onClick: () -> Unit) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(ShareAnyButtonShape)
                .background(colors.secondaryBg)
                .border(1.dp, colors.border, ShareAnyButtonShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = iconForCategory(tx.parsedCategory),
                contentDescription = null,
                tint = if (colors.isDark) colors.primaryText else colors.accent,
                modifier = Modifier.size(19.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.fileName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${tx.parsedDirection.label} · ${tx.parsedMode.label} · ${FormatUtils.formatBytes(tx.fileSize)}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (tx.parsedStatus.name == "COMPLETED") {
            Icon(Icons.Outlined.CheckCircle, contentDescription = "Completed", tint = colors.statusSuccess, modifier = Modifier.size(18.dp))
        } else {
            StatusPill(tx.parsedStatus.label, colors.statusError, showDot = false)
        }
    }
}
