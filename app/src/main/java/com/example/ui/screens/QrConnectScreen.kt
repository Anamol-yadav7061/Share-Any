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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.OneTimePairingTicket
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.ui.components.QrCodeCard
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyIconButton
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.ShareAnySegmentedTabs
import com.example.ui.theme.ShareAnyTokens

/**
 * Dedicated QR Connect hub unifying Share Session QR, One-Time Pairing QR,
 * Public Upload Dropzone QR, and camera QR Scanner launch.
 */
@Composable
fun QrConnectScreen(
    serverState: OfflineServerSnapshot,
    pairingTicket: OneTimePairingTicket?,
    pairingPin: String,
    onStartServer: () -> Unit,
    onGeneratePairingTicket: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onCopiedNotice: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    var modeTab by remember { mutableIntStateOf(0) }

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
                Column(modifier = Modifier.weight(1f)) {
                    Text("QR Connect", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                    Text("Scan or share a QR code across Android, Windows, macOS, Linux, or browser.", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                }
            }
        }

        item {
            ShareAnyPrimaryButton(
                text = "Scan Sender QR Code",
                icon = Icons.Outlined.QrCodeScanner,
                onClick = onOpenQrScanner,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            ShareAnySegmentedTabs(
                tabs = listOf("Session QR", "Pairing QR", "Dropzone QR"),
                selectedIndex = modeTab,
                onSelect = { modeTab = it },
                modifier = Modifier.fillMaxWidth(),
            )
        }

        when (modeTab) {
            0 -> {
                if (serverState.running && serverState.primaryUrl.isNotBlank()) {
                    item {
                        QrCodeCard(
                            title = "Live Session QR",
                            subtitle = "Receive Code: $pairingPin · Scan with any phone or open URL in a desktop browser.",
                            url = serverState.primaryUrl,
                            onCopied = { onCopiedNotice("Session link copied.") },
                        )
                    }
                } else {
                    item {
                        ShareAnyCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Local session is on standby", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(
                                    "Start the local Wi-Fi transfer server to generate a live QR code and shareable link without internet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                                ShareAnyPrimaryButton(
                                    text = "Start Local Session",
                                    icon = Icons.Outlined.Wifi,
                                    onClick = onStartServer,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            1 -> {
                if (pairingTicket != null && serverState.running && serverState.primaryUrl.isNotBlank()) {
                    item {
                        QrCodeCard(
                            title = "One-Time Pairing QR",
                            subtitle = "Single-use code ${pairingTicket.code}. Explicit approval is prompted on your device before pairing.",
                            url = "${serverState.primaryUrl.trimEnd('/')}/pair?code=${pairingTicket.code}",
                            onCopied = { onCopiedNotice("Pairing link copied.") },
                        )
                    }
                } else {
                    item {
                        ShareAnyCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Generate a one-time pairing QR", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(
                                    "Pairing codes expire automatically after 5 minutes and can only be used once.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                                if (!serverState.running) {
                                    ShareAnySecondaryButton(
                                        text = "Start Local Session First",
                                        icon = Icons.Outlined.Wifi,
                                        onClick = onStartServer,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                ShareAnyPrimaryButton(
                                    text = "Generate Pairing Code",
                                    icon = Icons.Outlined.Key,
                                    onClick = onGeneratePairingTicket,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                if (serverState.running && serverState.dropzoneUrl.isNotBlank()) {
                    item {
                        QrCodeCard(
                            title = "Public Upload Dropzone",
                            subtitle = "Senders can only upload into your Shared Inbox quarantine. No private files are exposed.",
                            url = serverState.dropzoneUrl,
                            onCopied = { onCopiedNotice("Dropzone link copied.") },
                        )
                    }
                } else {
                    item {
                        ShareAnyCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Dropzone offline", style = MaterialTheme.typography.titleSmall, color = colors.primaryText)
                                Text(
                                    "Start your local session to expose the drop-only upload QR code.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                )
                                ShareAnyPrimaryButton(
                                    text = "Start Local Session",
                                    icon = Icons.Outlined.Wifi,
                                    onClick = onStartServer,
                                    modifier = Modifier.fillMaxWidth(),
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
