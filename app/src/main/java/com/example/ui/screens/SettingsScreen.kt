package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.FormatUtils
import com.example.core.KeyboardShortcutsSpec
import com.example.core.LocalSettings
import com.example.core.NetworkRecommendation
import com.example.core.NotificationProfile
import com.example.core.ReceiverApprovalRule
import com.example.core.StorageStatus
import com.example.core.TempCleanupRetention
import com.example.transfer.offline.TempCleanupSummary
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyDangerButton
import com.example.ui.components.ShareAnyDropdown
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySwitch
import com.example.ui.components.StatusPill
import com.example.ui.components.ThemeSegmentedControl
import com.example.ui.theme.ShareAnyTokens
import com.example.ui.theme.ThemeMode
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: LocalSettings,
    networkRecommendation: NetworkRecommendation,
    storageStatus: StorageStatus,
    tempCleanupSummary: TempCleanupSummary,
    isGuestMode: Boolean,
    userEmail: String,
    userName: String,
    onSelectTheme: (ThemeMode) -> Unit,
    onSaveDeviceName: (String) -> Unit,
    onSaveEndpoint: (String) -> Unit,
    onSaveDefaults: (expiryMinutes: Int, downloadLimit: Int, passwordDefault: Boolean) -> Unit,
    onSaveAdvancedPrefs: (
        maxConcurrent: Int,
        bandwidthLimitKbps: Int,
        dataSaver: Boolean,
        guestMode: Boolean,
        autoOrganize: Boolean,
    ) -> Unit,
    onSelectApprovalRule: (ReceiverApprovalRule) -> Unit,
    onSelectNotificationProfile: (NotificationProfile) -> Unit,
    onSelectTempCleanupRetention: (TempCleanupRetention) -> Unit,
    onRunTempCleanupNow: () -> Unit,
    onAddTrustedDevice: (String) -> Unit,
    onRemoveTrustedDevice: (String) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onOpenPrivacyDiagnostics: () -> Unit,
    onOpenAbout: () -> Unit,
    onRequestSignIn: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var deviceName by remember(settings.deviceName) { mutableStateOf(settings.deviceName) }
    var endpoint by remember(settings.onlineEndpointUrl) { mutableStateOf(settings.onlineEndpointUrl) }
    var trustedInput by remember { mutableStateOf("") }

    val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    val nearbyPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }
    val nearbyGranted = ContextCompat.checkSelfPermission(context, nearbyPermission) == PackageManager.PERMISSION_GRANTED
    val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
        }

        // Theme System — Visual Preview Cards matching Reference Design
        item {
            ShareAnyCard {
                SectionHeader("Appearance")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ThemePreviewCard(
                        title = "Dark Mode",
                        subtitle = "Monochrome",
                        selected = settings.themeMode == ThemeMode.DARK,
                        swatchBg = Color(0xFF0B0C0E),
                        swatchCard = Color(0xFF191C21),
                        swatchBar = Color(0xFFF4F5F7),
                        onClick = { onSelectTheme(ThemeMode.DARK) },
                        modifier = Modifier.weight(1f),
                    )
                    ThemePreviewCard(
                        title = "Light Mode",
                        subtitle = "Blue Accent",
                        selected = settings.themeMode == ThemeMode.LIGHT,
                        swatchBg = Color(0xFFF4F6FA),
                        swatchCard = Color(0xFFFFFFFF),
                        swatchBar = Color(0xFF1D63ED),
                        onClick = { onSelectTheme(ThemeMode.LIGHT) },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(10.dp))
                ThemeSegmentedControl(selected = settings.themeMode, onSelect = onSelectTheme)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Pure monochrome Black/Charcoal/Silver/White in Dark Mode; clean White/Silver/Blue in Light Mode.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mutedText,
                )
            }
        }

        // Device Identity
        item {
            ShareAnyCard {
                SectionHeader("Device Identity")
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = { deviceName = it.take(40) },
                    label = { Text("Visible device name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                ShareAnyPrimaryButton(
                    text = "Save device name",
                    onClick = { onSaveDeviceName(deviceName) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Receiver Approval Rules
        item {
            ShareAnyCard {
                SectionHeader("Receiver Approval Rules")
                Spacer(Modifier.height(8.dp))
                ShareAnyDropdown(
                    label = "Incoming file policy",
                    options = ReceiverApprovalRule.entries,
                    selected = settings.receiverApprovalRule,
                    optionLabel = { it.label },
                    onSelect = onSelectApprovalRule,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    settings.receiverApprovalRule.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        // Custom Notification Profiles
        item {
            ShareAnyCard {
                SectionHeader("Custom Notification Profiles")
                Spacer(Modifier.height(8.dp))
                ShareAnyDropdown(
                    label = "Alert profile",
                    options = NotificationProfile.entries,
                    selected = settings.notificationProfile,
                    optionLabel = { it.label },
                    onSelect = onSelectNotificationProfile,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    settings.notificationProfile.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
            }
        }

        // Automatic Temp File Cleanup
        item {
            ShareAnyCard {
                SectionHeader("Temporary File Cleanup")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Only clears cache, archive staging files, and incomplete .part downloads. Completed files inside Downloads/ShareAny/ are never deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Cache: ${FormatUtils.formatBytes(tempCleanupSummary.cacheBytes)} · Archives: ${FormatUtils.formatBytes(tempCleanupSummary.archiveStagingBytes)} · Partial: ${FormatUtils.formatBytes(tempCleanupSummary.partialBytes)} (${tempCleanupSummary.fileCount} file(s))",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TempCleanupRetention.entries.forEach { opt ->
                        FilterChip(
                            selected = settings.tempCleanupRetention == opt,
                            onClick = { onSelectTempCleanupRetention(opt) },
                            label = { Text(opt.label) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ShareAnySecondaryButton(
                    text = "Clean Temp Now (${FormatUtils.formatBytes(tempCleanupSummary.totalBytes)})",
                    icon = Icons.Outlined.CleaningServices,
                    onClick = onRunTempCleanupNow,
                    enabled = tempCleanupSummary.fileCount > 0,
                    modifier = Modifier.fillMaxWidth().testTag("clean_temp_now_button"),
                )
            }
        }

        // Default Transfer Security
        item {
            ShareAnyCard {
                SectionHeader("Default Transfer Security")
                Spacer(Modifier.height(10.dp))
                Text("Default expiration", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15m", 60 to "1h", 360 to "6h", 1440 to "24h").forEach { (mins, label) ->
                        FilterChip(
                            selected = settings.defaultExpiryMinutes == mins,
                            onClick = { onSaveDefaults(mins, settings.defaultDownloadLimit, settings.defaultPasswordEnabled) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Default download limit", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "1", 5 to "5", 10 to "10", 0 to "Unlimited").forEach { (lim, label) ->
                        FilterChip(
                            selected = settings.defaultDownloadLimit == lim,
                            onClick = { onSaveDefaults(settings.defaultExpiryMinutes, lim, settings.defaultPasswordEnabled) },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Require passcode by default", style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
                    Switch(
                        checked = settings.defaultPasswordEnabled,
                        onCheckedChange = { onSaveDefaults(settings.defaultExpiryMinutes, settings.defaultDownloadLimit, it) },
                    )
                }
            }
        }

        // Online HTTPS Receiver Endpoint
        item {
            ShareAnyCard {
                SectionHeader("Online Transfer Endpoint (Optional)")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Connect your deployed SHARE ANY Web Receiver / S3-compatible HTTPS backend (included in /web-receiver/) for internet-wide uploads.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = endpoint,
                    onValueChange = { endpoint = it.take(300) },
                    label = { Text("HTTPS Endpoint URL") },
                    placeholder = { Text("https://share.yourdomain.com") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("online_endpoint_input"),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShareAnySecondaryButton(
                        text = "Clear",
                        onClick = {
                            endpoint = ""
                            onSaveEndpoint("")
                        },
                        modifier = Modifier.weight(1f),
                    )
                    ShareAnyPrimaryButton(
                        text = "Save URL",
                        onClick = { onSaveEndpoint(endpoint) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Advanced Transfer Queue & Performance
        item {
            ShareAnyCard {
                SectionHeader("Smart Transfer Queue & Performance")
                Spacer(Modifier.height(10.dp))
                Text("Max concurrent transfers", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(1, 2, 3, 4, 6).forEach { count ->
                        FilterChip(
                            selected = settings.maxConcurrentTransfers == count,
                            onClick = {
                                onSaveAdvancedPrefs(
                                    count,
                                    settings.bandwidthLimitKbps,
                                    settings.dataSaverEnabled,
                                    settings.guestReceiveMode,
                                    settings.autoOrganizeReceived,
                                )
                            },
                            label = { Text("$count") },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Bandwidth limit (local server)", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                Spacer(Modifier.height(4.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    listOf(0 to "Unlimited", 512 to "512 KB/s", 2048 to "2 MB/s", 10240 to "10 MB/s").forEach { (kbps, label) ->
                        FilterChip(
                            selected = settings.bandwidthLimitKbps == kbps,
                            onClick = {
                                onSaveAdvancedPrefs(
                                    settings.maxConcurrentTransfers,
                                    kbps,
                                    settings.dataSaverEnabled,
                                    settings.guestReceiveMode,
                                    settings.autoOrganizeReceived,
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingToggleRow(
                    title = "Data Saver Mode",
                    subtitle = "Prefer offline Wi-Fi/Hotspot on metered cellular connections",
                    checked = settings.dataSaverEnabled,
                    onCheckedChange = {
                        onSaveAdvancedPrefs(
                            settings.maxConcurrentTransfers,
                            settings.bandwidthLimitKbps,
                            it,
                            settings.guestReceiveMode,
                            settings.autoOrganizeReceived,
                        )
                    },
                )
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                SettingToggleRow(
                    title = "Guest Receive Mode",
                    subtitle = "Allow browsers on your LAN to upload files without signing in",
                    checked = settings.guestReceiveMode,
                    onCheckedChange = {
                        onSaveAdvancedPrefs(
                            settings.maxConcurrentTransfers,
                            settings.bandwidthLimitKbps,
                            settings.dataSaverEnabled,
                            it,
                            settings.autoOrganizeReceived,
                        )
                    },
                )
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                SettingToggleRow(
                    title = "Auto-Organize Received Files",
                    subtitle = "Sort incoming downloads into category folders inside ShareAny",
                    checked = settings.autoOrganizeReceived,
                    onCheckedChange = {
                        onSaveAdvancedPrefs(
                            settings.maxConcurrentTransfers,
                            settings.bandwidthLimitKbps,
                            settings.dataSaverEnabled,
                            settings.guestReceiveMode,
                            it,
                        )
                    },
                )
            }
        }

        // Trusted Devices
        item {
            ShareAnyCard {
                SectionHeader("Trusted Devices")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = trustedInput,
                        onValueChange = { trustedInput = it.take(60) },
                        label = { Text("Device name") },
                        placeholder = { Text("e.g. Work MacBook Pro") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("trusted_device_input"),
                    )
                    ShareAnyPrimaryButton(
                        text = "Add",
                        onClick = {
                            if (trustedInput.isNotBlank()) {
                                onAddTrustedDevice(trustedInput)
                                trustedInput = ""
                            }
                        },
                        enabled = trustedInput.isNotBlank(),
                        modifier = Modifier.testTag("add_trusted_device_button"),
                    )
                }
                Spacer(Modifier.height(10.dp))
                if (settings.trustedDevices.isEmpty()) {
                    Text(
                        "No trusted devices saved yet. Add personal laptops or phones for quick reference and auto-accept rules.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText,
                    )
                } else {
                    settings.trustedDevices.sorted().forEachIndexed { idx, name ->
                        if (idx > 0) HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRemoveTrustedDevice(name) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Remove $name", tint = colors.mutedText)
                            }
                        }
                    }
                }
            }
        }

        // Keyboard Shortcuts Guide (Android hardware keyboards + Desktop spec)
        item {
            ShareAnyCard {
                SectionHeader("Keyboard Shortcuts (Android & Desktop)")
                Spacer(Modifier.height(6.dp))
                Text(
                    "Works with hardware keyboards on Android tablets/foldables/Chromebooks and the SHARE ANY desktop app specification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(8.dp))
                KeyboardShortcutsSpec.items.forEachIndexed { idx, item ->
                    if (idx > 0) HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(item.action, style = MaterialTheme.typography.bodySmall, color = colors.primaryText, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            item.keys,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.secondaryText,
                        )
                    }
                }
            }
        }

        // Connection Diagnostics & Storage
        item {
            ShareAnyCard {
                SectionHeader(
                    title = "Connection Diagnostics",
                    trailing = {
                        IconButton(onClick = onRefreshDiagnostics) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh diagnostics", tint = colors.secondaryText)
                        }
                    },
                )
                Spacer(Modifier.height(6.dp))
                GuideRow(
                    title = networkRecommendation.connectionType,
                    requirement = if (networkRecommendation.internetAvailable) "Internet" else "Offline LAN",
                    description = "${networkRecommendation.recommendedMode} — ${networkRecommendation.reason}",
                )
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 10.dp))
                GuideRow(
                    title = "Available Storage",
                    requirement = if (storageStatus.totalBytes > 0L) FormatUtils.formatBytes(storageStatus.freeBytes) else "Unknown",
                    description = if (storageStatus.totalBytes > 0L) {
                        "Free out of ${FormatUtils.formatBytes(storageStatus.totalBytes)} total. Incoming browser uploads are checked before writing."
                    } else {
                        "Storage capacity could not be read on this volume."
                    },
                )
            }
        }

        // Privacy & Permission Center
        item {
            ShareAnyCard {
                SectionHeader("Privacy & Permission Center")
                Spacer(Modifier.height(8.dp))
                PermissionStatusRow("Camera (QR scanner)", cameraGranted)
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                PermissionStatusRow(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "Nearby Wi-Fi Devices" else "Location (Wi-Fi Direct)",
                    nearbyGranted,
                )
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 8.dp))
                PermissionStatusRow("Transfer Notifications", notifGranted)
                Spacer(Modifier.height(12.dp))
                ShareAnySecondaryButton(
                    text = "Manage permissions in Android Settings",
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("open_app_permissions_button"),
                )
            }
        }

        // Honest Connection Guide & Platform Matrix
        item {
            ShareAnyCard {
                SectionHeader("Connection Guide & Capabilities")
                Spacer(Modifier.height(10.dp))
                GuideRow("Local Wi-Fi", "No internet", "Both devices join the same Wi-Fi router. Scan QR or open the IP URL in any browser.")
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 10.dp))
                GuideRow("Wi-Fi Hotspot", "No internet", "Turn on mobile hotspot on one device, connect the receiver, then open the local QR link.")
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 10.dp))
                GuideRow("Wi-Fi Direct", "No internet", "Android peer discovery only. macOS, iOS, and some browsers do not support Wi-Fi Direct; use Hotspot instead.")
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 10.dp))
                GuideRow("Online Link", "Internet required", "Streams encrypted over HTTPS to your configured receiver endpoint with link expiry and download limits.")
                HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 10.dp))
                GuideRow("Security", "Always active", "64 KB streaming, SHA-256 verification, rate limiting, no directory listing, and files are never auto-executed.")
            }
        }

        // Account (Optional — never forced)
        item {
            ShareAnyCard {
                SectionHeader("Account (Optional)")
                Spacer(Modifier.height(8.dp))
                if (isGuestMode) {
                    Text("Guest Mode Active", style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    Text(
                        "You have full access to offline and online sharing without an account. Sign in with Google only if you want cloud-synced history and clipboard.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    Spacer(Modifier.height(10.dp))
                    ShareAnyPrimaryButton(
                        text = "Optional: Sign in with Google",
                        onClick = onRequestSignIn,
                        modifier = Modifier.fillMaxWidth().testTag("optional_sign_in_button"),
                    )
                } else {
                    Text(userName.ifBlank { "Signed-in User" }, style = MaterialTheme.typography.titleMedium, color = colors.primaryText)
                    if (userEmail.isNotBlank()) {
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                    }
                    Spacer(Modifier.height(10.dp))
                    ShareAnyDangerButton(
                        text = "Switch back to Guest Mode (Sign out)",
                        onClick = onSignOut,
                        modifier = Modifier.fillMaxWidth().testTag("sign_out_button"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                ShareAnySecondaryButton(
                    text = "Open Privacy, Pairing & Reports",
                    onClick = onOpenPrivacyDiagnostics,
                    modifier = Modifier.fillMaxWidth().testTag("open_privacy_diagnostics_button"),
                )
            }
        }

        // About SHARE ANY
        item {
            ShareAnyCard {
                SectionHeader("About SHARE ANY")
                Spacer(Modifier.height(6.dp))
                Text("SHARE ANY v1.0", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                Text(
                    "Independent cross-platform online and offline file-sharing application for Android, Windows, macOS, Linux, and Web browsers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.secondaryText,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Contact: anamolsir7061@gmail.com",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                )
                Spacer(Modifier.height(10.dp))
                ShareAnySecondaryButton(
                    text = "About SHARE ANY",
                    onClick = onOpenAbout,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun GuideRow(title: String, requirement: String, description: String) {
    val colors = ShareAnyTokens.colors
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
            Spacer(Modifier.width(8.dp))
            StatusPill(
                requirement,
                if (requirement == "No internet") colors.statusSuccess else colors.statusActive,
                showDot = false,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.mutedText)
        }
        ShareAnySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    swatchBg: Color,
    swatchCard: Color,
    swatchBar: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ShareAnyTokens.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.elevatedBg else colors.secondaryBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.border,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(swatchBg)
                .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                .padding(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(swatchCard)
                    .align(Alignment.TopStart),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.45f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(swatchBar)
                    .align(Alignment.BottomStart),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Selected theme",
                    tint = colors.accent,
                    modifier = Modifier.size(16.dp).align(Alignment.TopEnd),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = colors.primaryText, maxLines = 1)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = colors.mutedText, maxLines = 1)
    }
}

@Composable
private fun PermissionStatusRow(label: String, granted: Boolean) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.primaryText)
        StatusPill(
            label = if (granted) "Granted" else "Not granted",
            toneColor = if (granted) colors.statusSuccess else colors.mutedText,
            showDot = false,
        )
    }
}
