package com.example.ui.screens

import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.OneTimePairingTicket
import com.example.data.FavoriteDeviceEntry
import com.example.data.PairedDeviceGrant
import com.example.transfer.offline.DiscoveredDevice
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.ui.components.EmptyStateView
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyIconButton
import com.example.ui.components.ShareAnyOutlineButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnyRadarRing
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySwitch
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShareAnyTokens

/**
 * Unified Nearby Devices & Device Connection Interface (bottom nav tab on Mobile, Sidebar route on Desktop).
 * Combines LAN mDNS discovery, Wi-Fi Direct peers, active browser sessions, paired devices, and one-time pairing.
 */
@Composable
fun DevicesScreen(
    serverState: OfflineServerSnapshot,
    nsdDevices: List<DiscoveredDevice>,
    nsdStatus: String,
    wifiDirectPeers: List<DiscoveredDevice>,
    wifiDirectStatus: String,
    wifiDirectSupported: Boolean,
    wifiDirectPermission: String,
    pairedDevices: List<PairedDeviceGrant>,
    pairingTicket: OneTimePairingTicket?,
    favoriteDevices: List<FavoriteDeviceEntry>,
    onStartDiscovery: () -> Unit,
    onStopDiscovery: () -> Unit,
    onStartWifiDirect: () -> Unit,
    onOpenQrConnect: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onConnectUrl: (String) -> Unit,
    onGeneratePairingTicket: () -> Unit,
    onRevokePairingTicket: () -> Unit,
    onTogglePairedRemote: (String, Boolean) -> Unit,
    onRevokePairedDevice: (String) -> Unit,
    onToggleFavoriteDevice: (id: String, name: String, platform: String) -> Unit,
    onOpenSend: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var pendingConsent by remember { mutableStateOf<DiscoveredDevice?>(null) }
    var scanningActive by remember { mutableStateOf(false) }

    val favIds = remember(favoriteDevices) { favoriteDevices.map { it.id }.toSet() }
    val nearbyAll = remember(nsdDevices, wifiDirectPeers) { nsdDevices + wifiDirectPeers }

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nearby Devices",
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.primaryText,
                    )
                    Text(
                        text = "Discover local peers, connect with explicit consent, and manage paired device permissions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ShareAnyIconButton(
                    icon = Icons.Outlined.QrCode2,
                    contentDescription = "Open QR Connect",
                    outlined = true,
                    onClick = onOpenQrConnect,
                    modifier = Modifier.testTag("devices_qr_connect_button"),
                )
            }
        }

        // Radar Discovery Card
        item {
            ShareAnyCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ShareAnyRadarRing(
                        title = if (nearbyAll.isNotEmpty()) "${nearbyAll.size} Found" else if (scanningActive) "Scanning..." else "Ready to Discover",
                        subtitle = if (nsdStatus.isNotBlank()) nsdStatus else "Tap Scan to search local Wi-Fi",
                        active = scanningActive || serverState.running,
                        icon = Icons.Outlined.Radar,
                        onClick = {
                            scanningActive = !scanningActive
                            if (scanningActive) onStartDiscovery() else onStopDiscovery()
                        },
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ShareAnyPrimaryButton(
                            text = if (scanningActive) "Stop Scan" else "Scan LAN",
                            icon = Icons.Outlined.Wifi,
                            onClick = {
                                scanningActive = !scanningActive
                                if (scanningActive) onStartDiscovery() else onStopDiscovery()
                            },
                            modifier = Modifier.weight(1f).testTag("devices_scan_lan_button"),
                        )
                        ShareAnySecondaryButton(
                            text = "Scan QR",
                            icon = Icons.Outlined.QrCodeScanner,
                            onClick = onOpenQrScanner,
                            modifier = Modifier.weight(1f).testTag("devices_scan_qr_button"),
                        )
                    }
                    if (wifiDirectSupported) {
                        Spacer(Modifier.height(8.dp))
                        ShareAnyOutlineButton(
                            text = "Wi-Fi Direct Peers",
                            icon = Icons.Outlined.Devices,
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, wifiDirectPermission) == PackageManager.PERMISSION_GRANTED
                                if (granted) onStartWifiDirect() else p2pPermLauncher.launch(wifiDirectPermission)
                            },
                            modifier = Modifier.fillMaxWidth().testTag("devices_wifi_direct_button"),
                        )
                        if (wifiDirectStatus.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(wifiDirectStatus, style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                        }
                    }
                }
            }
        }

        // Connected Browser Peers
        if (serverState.connectedPeers.isNotEmpty()) {
            item {
                SectionHeader("Connected Browser Sessions (${serverState.connectedPeers.size})")
            }
            items(serverState.connectedPeers, key = { "peer_$it" }) { peer ->
                val id = "browser_$peer"
                val isFav = favIds.contains(id)
                ShareAnyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DeviceIconTile(platform = "Browser")
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Connected over local Wi-Fi", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                        StatusPill("Online", colors.statusSuccess)
                        ShareAnyIconButton(
                            icon = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = if (isFav) "Remove from favorites" else "Add to favorites",
                            onClick = { onToggleFavoriteDevice(id, peer, "Browser") },
                            tint = if (isFav) colors.accent else colors.mutedText,
                        )
                    }
                }
            }
        }

        // Nearby Discovered Devices
        item {
            SectionHeader(
                title = "Discovered Nearby (${nearbyAll.size})",
                trailing = {
                    if (serverState.running) {
                        ShareAnyGhostButton(text = "Send Queue", onClick = onOpenSend)
                    }
                },
            )
        }
        if (nearbyAll.isEmpty()) {
            item {
                ShareAnyCard {
                    EmptyStateView(
                        icon = Icons.Outlined.Devices,
                        title = "No nearby devices found yet",
                        subtitle = "Make sure the other device is on the same Wi-Fi network with SHARE ANY open, or connect via QR Connect.",
                    )
                }
            }
        } else {
            items(nearbyAll, key = { "${it.host}:${it.port}:${it.displayName}" }) { device ->
                val devId = "lan_${device.displayName}_${device.host}"
                val isFav = favIds.contains(devId)
                ShareAnyCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        DeviceIconTile(platform = device.source)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(device.displayName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${device.source} · ${device.host}:${device.port}", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        ShareAnyIconButton(
                            icon = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                            contentDescription = "Favorite device",
                            onClick = { onToggleFavoriteDevice(devId, device.displayName, device.source) },
                            tint = if (isFav) colors.accent else colors.mutedText,
                        )
                        Spacer(Modifier.width(4.dp))
                        ShareAnySecondaryButton(
                            text = "Connect",
                            onClick = { pendingConsent = device },
                            modifier = Modifier.testTag("connect_device_button"),
                        )
                    }
                }
            }
        }

        // One-Time Secure Device Pairing
        item {
            ShareAnyCard {
                SectionHeader("One-Time Secure Pairing")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Generate a single-use 5-minute code so another device can request pairing. Explicit approval is always required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(12.dp))
                if (pairingTicket != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(ShareAnyButtonShape)
                            .background(colors.secondaryBg)
                            .border(1.dp, colors.borderStrong, ShareAnyButtonShape)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("ACTIVE PAIRING CODE", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                            Text(
                                text = pairingTicket.code,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.primaryText,
                            )
                        }
                        ShareAnyDangerButton(text = "Revoke", onClick = onRevokePairingTicket)
                    }
                } else {
                    ShareAnyPrimaryButton(
                        text = "Generate Pairing Code",
                        icon = Icons.Outlined.Key,
                        onClick = onGeneratePairingTicket,
                        modifier = Modifier.fillMaxWidth().testTag("devices_generate_pair_code"),
                    )
                }
            }
        }

        // Paired & Authorized Devices
        item {
            SectionHeader("Paired Devices (${pairedDevices.size})")
        }
        if (pairedDevices.isEmpty()) {
            item {
                ShareAnyCard {
                    Text(
                        text = "No paired devices yet. Use One-Time Pairing above to authorize trusted devices and optional remote transfer control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                }
            }
        } else {
            items(pairedDevices, key = { it.id }) { grant ->
                val isFav = favIds.contains("pair_${grant.id}")
                ShareAnyCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DeviceIconTile(platform = "Paired")
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(grant.deviceName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(
                                    if (grant.remoteControlGranted) "Paired · Remote control enabled" else "Paired · Transfer only",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                            }
                            ShareAnyIconButton(
                                icon = if (isFav) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "Favorite paired device",
                                onClick = { onToggleFavoriteDevice("pair_${grant.id}", grant.deviceName, "Paired Device") },
                                tint = if (isFav) colors.accent else colors.mutedText,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ShareAnySwitch(
                                    checked = grant.remoteControlGranted,
                                    onCheckedChange = { onTogglePairedRemote(grant.id, it) },
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Allow Remote Control", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                            }
                            ShareAnyDangerButton(text = "Revoke", onClick = { onRevokePairedDevice(grant.id) })
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    pendingConsent?.let { peer ->
        AlertDialog(
            onDismissRequest = { pendingConsent = null },
            containerColor = colors.cardBg,
            title = { Text("Connect to ${peer.displayName}?", color = colors.primaryText) },
            text = {
                Text(
                    "Open http://${peer.host}:${peer.port}/ to connect with this ${peer.source} peer? You will approve any file transfers before they start.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            },
            confirmButton = {
                ShareAnyPrimaryButton(
                    text = "Connect",
                    icon = Icons.Outlined.Link,
                    onClick = {
                        val target = "http://${peer.host}:${peer.port}/"
                        pendingConsent = null
                        onConnectUrl(target)
                    },
                )
            },
            dismissButton = {
                ShareAnyGhostButton(text = "Cancel", onClick = { pendingConsent = null })
            },
        )
    }
}

@Composable
private fun DeviceIconTile(platform: String) {
    val colors = ShareAnyTokens.colors
    val icon = when {
        platform.contains("phone", ignoreCase = true) || platform.contains("android", ignoreCase = true) -> Icons.Outlined.Smartphone
        platform.contains("mac", ignoreCase = true) || platform.contains("win", ignoreCase = true) || platform.contains("linux", ignoreCase = true) || platform.contains("browser", ignoreCase = true) -> Icons.Outlined.Computer
        else -> Icons.Outlined.Devices
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(colors.secondaryBg)
            .border(1.dp, colors.border, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (colors.isDark) colors.primaryText else colors.accent, modifier = Modifier.size(20.dp))
    }
}
