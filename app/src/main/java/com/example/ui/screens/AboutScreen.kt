package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.SectionHeader
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyLogoBadge
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShareAnyTokens

/**
 * Dedicated About SHARE ANY screen reflecting independent cross-platform identity.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutScreen(
    onOpenPrivacy: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val colors = ShareAnyTokens.colors

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("About", style = MaterialTheme.typography.headlineMedium, color = colors.primaryText)
        }

        item {
            ShareAnyCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ShareAnyLogoBadge(badgeSize = 68.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "SHARE ANY",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = colors.primaryText,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Share Anything. Anywhere.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.secondaryText,
                    )
                    Spacer(Modifier.height(10.dp))
                    StatusPill(label = "Version 1.0.0 · Independent", toneColor = colors.statusSuccess)
                }
            }
        }

        item {
            ShareAnyCard {
                SectionHeader("Supported Platforms")
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlatformChip("Android", Icons.Outlined.Android)
                    PlatformChip("Windows", Icons.Outlined.Computer)
                    PlatformChip("macOS", Icons.Outlined.LaptopMac)
                    PlatformChip("Linux", Icons.Outlined.Computer)
                    PlatformChip("Web Browser", Icons.Outlined.Language)
                }
            }
        }

        item {
            ShareAnyCard {
                SectionHeader("Core Principles")
                Spacer(Modifier.height(10.dp))
                val pillars = listOf(
                    "Guest Mode First — Complete offline & online sharing without forced sign-in.",
                    "Browser Receiver — Receivers on any OS need only a browser; zero app install required.",
                    "Verified Integrity — SHA-256 verification on transferred files and safe archive extraction.",
                    "User Approval — Explicit consent for pairing, incoming Inbox files, and remote controls.",
                    "Privacy-Safe Diagnostics — Sensitive tokens, IPs, and URIs are redacted before export.",
                )
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    pillars.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircleOutline,
                                contentDescription = null,
                                tint = if (colors.isDark) colors.primaryText else colors.accent,
                                modifier = Modifier.size(18.dp).padding(top = 1.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(line, style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShareAnySecondaryButton(
                    text = "Privacy & Security",
                    icon = Icons.Outlined.Shield,
                    onClick = onOpenPrivacy,
                    modifier = Modifier.weight(1f),
                )
                ShareAnySecondaryButton(
                    text = "Settings",
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun PlatformChip(label: String, icon: ImageVector) {
    val colors = ShareAnyTokens.colors
    Row(
        modifier = Modifier
            .clip(ShareAnyButtonShape)
            .background(colors.secondaryBg)
            .border(1.dp, colors.border, ShareAnyButtonShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.primaryText)
    }
}
