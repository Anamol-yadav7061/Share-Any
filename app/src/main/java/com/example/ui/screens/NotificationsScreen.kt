package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.NotificationProfile
import com.example.data.AppNotificationItem
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShareAnyTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * In-app Notifications Center displaying live transfer, inbox, pairing, and alert events.
 */
@Composable
fun NotificationsScreen(
    notifications: List<AppNotificationItem>,
    profile: NotificationProfile,
    pendingInboxCount: Int,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit,
    onOpenInbox: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    var filterTab by remember { mutableIntStateOf(0) }
    val fmt = remember { SimpleDateFormat("HH:mm · MMM d", Locale.getDefault()) }

    val filtered = remember(notifications, filterTab) {
        when (filterTab) {
            1 -> notifications.filter { it.category == "TRANSFER" }
            2 -> notifications.filter { it.category == "INBOX" || it.category == "PAIRING" }
            3 -> notifications.filter { it.category == "ERROR" }
            else -> notifications
        }
    }
    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Notifications", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                    Text(
                        text = "Profile: ${profile.label}${if (unreadCount > 0) " · $unreadCount unread" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
                ShareAnySecondaryButton(text = "Profile", onClick = onOpenSettings)
            }
        }

        if (pendingInboxCount > 0) {
            item {
                ShareAnyCard(onClick = onOpenInbox) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Inbox, contentDescription = null, tint = if (colors.isDark) colors.primaryText else colors.accent, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("$pendingInboxCount Pending Inbox File(s)", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text("Waiting for your explicit approval", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                        }
                        StatusPill("Review", colors.statusWarning)
                    }
                }
            }
        }

        item {
            ShareAnySegmentedTabs(
                tabs = listOf("All", "Transfers", "Security", "Alerts"),
                selectedIndex = filterTab,
                onSelect = { filterTab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (notifications.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShareAnySecondaryButton(
                        text = "Mark all read",
                        enabled = unreadCount > 0,
                        onClick = onMarkAllRead,
                        modifier = Modifier.weight(1f),
                    )
                    ShareAnyDangerButton(
                        text = "Clear all",
                        onClick = onClearAll,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ShareAnyCard {
                    EmptyStateView(
                        icon = Icons.Outlined.NotificationsNone,
                        title = "All caught up",
                        subtitle = "Transfer updates, pairing requests, Inbox arrivals, and alerts will appear here in real time.",
                    )
                }
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                val icon = when (item.category) {
                    "TRANSFER" -> Icons.Outlined.SwapVert
                    "INBOX" -> Icons.Outlined.Inbox
                    "PAIRING" -> Icons.Outlined.Key
                    "ERROR" -> Icons.Outlined.ErrorOutline
                    else -> Icons.Outlined.Notifications
                }
                val tone = when (item.category) {
                    "ERROR" -> colors.statusError
                    "INBOX", "PAIRING" -> colors.statusWarning
                    else -> colors.statusSuccess
                }
                ShareAnyCard(
                    containerColor = if (!item.read) colors.elevatedBg else colors.cardBg,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(ShareAnyButtonShape)
                                .background(colors.secondaryBg)
                                .border(1.dp, colors.border, ShareAnyButtonShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = tone, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (!item.read) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colors.accent))
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(item.body, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            Spacer(Modifier.height(4.dp))
                            Text(fmt.format(Date(item.timestampMillis)), style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
