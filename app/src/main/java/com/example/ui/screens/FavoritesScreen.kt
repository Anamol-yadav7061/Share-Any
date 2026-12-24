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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.data.ClipboardItem
import com.example.data.FavoriteDeviceEntry
import com.example.data.TransferRecord
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyIconButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.iconForCategory
import com.example.ui.theme.ShareAnyTokens
import com.example.ui.viewmodel.StreamUiState

/**
 * Dedicated Favorites screen collecting starred transfers, starred clipboard snippets, and pinned devices.
 */
@Composable
fun FavoritesScreen(
    transfersState: StreamUiState<List<TransferRecord>>,
    clipsState: StreamUiState<List<ClipboardItem>>,
    favoriteDevices: List<FavoriteDeviceEntry>,
    onToggleTransferFavorite: (TransferRecord) -> Unit,
    onToggleClipFavorite: (ClipboardItem) -> Unit,
    onRemoveFavoriteDevice: (String) -> Unit,
    onCopiedNotice: (String) -> Unit,
) {
    val colors = ShareAnyTokens.colors
    val clipboard = LocalClipboardManager.current
    var tabIndex by remember { mutableIntStateOf(0) }

    val favTransfers = remember(transfersState) {
        (transfersState as? StreamUiState.Success)?.data?.filter { it.favorite }.orEmpty()
    }
    val favClips = remember(clipsState) {
        (clipsState as? StreamUiState.Success)?.data?.filter { it.favorite }.orEmpty()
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
                Text("Favorites", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
                Text(
                    text = "Quickly access your starred files, saved links & text snippets, and pinned devices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        item {
            ShareAnySegmentedTabs(
                tabs = listOf(
                    "Files (${favTransfers.size})",
                    "Clips (${favClips.size})",
                    "Devices (${favoriteDevices.size})",
                ),
                selectedIndex = tabIndex,
                onSelect = { tabIndex = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (tabIndex) {
            0 -> {
                if (favTransfers.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.StarBorder,
                                title = "No favorite files yet",
                                subtitle = "Tap the star icon on any transfer in History to pin it here for quick lookup.",
                            )
                        }
                    }
                } else {
                    items(favTransfers, key = { it.id }) { tx ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                    Text(tx.fileName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${tx.parsedDirection.label} · ${FormatUtils.formatBytes(tx.fileSize)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.secondaryText,
                                    )
                                }
                                ShareAnyIconButton(
                                    icon = Icons.Outlined.Star,
                                    contentDescription = "Remove favorite",
                                    tint = colors.accent,
                                    onClick = { onToggleTransferFavorite(tx) },
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                if (favClips.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.StarBorder,
                                title = "No favorite snippets yet",
                                subtitle = "Star important notes or links in the Clipboard tab to save them here.",
                            )
                        }
                    }
                } else {
                    items(favClips, key = { it.id }) { clip ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(clip.title.ifBlank { "Snippet" }, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(clip.content, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                ShareAnyIconButton(
                                    icon = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy snippet",
                                    onClick = {
                                        clipboard.setText(AnnotatedString(clip.content))
                                        onCopiedNotice("Snippet copied.")
                                    },
                                )
                                ShareAnyIconButton(
                                    icon = Icons.Outlined.Star,
                                    contentDescription = "Remove favorite",
                                    tint = colors.accent,
                                    onClick = { onToggleClipFavorite(clip) },
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                if (favoriteDevices.isEmpty()) {
                    item {
                        ShareAnyCard {
                            EmptyStateView(
                                icon = Icons.Outlined.Devices,
                                title = "No pinned devices yet",
                                subtitle = "Tap the star on any nearby, browser, or paired device to keep it close.",
                            )
                        }
                    }
                } else {
                    items(favoriteDevices, key = { it.id }) { dev ->
                        ShareAnyCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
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
                                    Icon(Icons.Outlined.Devices, contentDescription = null, tint = if (colors.isDark) colors.primaryText else colors.accent, modifier = Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(dev.platform, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                                }
                                StatusPill("Pinned", colors.statusActive, showDot = false)
                                ShareAnyIconButton(
                                    icon = Icons.Outlined.Star,
                                    contentDescription = "Unpin device",
                                    tint = colors.accent,
                                    onClick = { onRemoveFavoriteDevice(dev.id) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}
