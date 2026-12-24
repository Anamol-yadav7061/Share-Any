package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.core.FormatUtils
import com.example.data.FileCategory
import com.example.ui.theme.ShareAnyTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class PreviewTarget(
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: FileCategory,
    val sha256: String = "",
    val localPath: String = "",
    val contentUri: Uri? = null,
)

/**
 * Safe, read-only in-app file preview sheet.
 * Bounded to 64 KB for text previews to protect low-memory devices.
 * Never auto-executes APKs or scripts — opening externally requires an explicit user tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePreviewSheet(
    target: PreviewTarget,
    onDismiss: () -> Unit,
    onStatusNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    var textSnippet by remember(target) { mutableStateOf<String?>(null) }
    var textTruncated by remember(target) { mutableStateOf(false) }

    val resolvedUri = remember(target) {
        when {
            target.contentUri != null -> target.contentUri
            target.localPath.isNotBlank() && File(target.localPath).exists() -> Uri.fromFile(File(target.localPath))
            else -> null
        }
    }

    LaunchedEffect(target) {
        val ext = target.name.substringAfterLast('.', "").lowercase()
        val isTextLike = target.category == FileCategory.TEXT ||
            ext in setOf("txt", "md", "json", "csv", "log", "xml", "yaml", "yml", "kt", "js", "py", "html")
        if (isTextLike && resolvedUri != null) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val stream = when {
                        target.contentUri != null -> context.contentResolver.openInputStream(target.contentUri)
                        target.localPath.isNotBlank() -> File(target.localPath).inputStream()
                        else -> null
                    }
                    stream?.use { input ->
                        val maxBytes = 64 * 1024
                        val buf = ByteArray(maxBytes + 1)
                        val read = input.read(buf)
                        if (read > 0) {
                            textTruncated = read > maxBytes
                            textSnippet = String(buf, 0, minOf(read, maxBytes), Charsets.UTF_8)
                        }
                    }
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.cardBg,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = target.name,
                style = MaterialTheme.typography.titleLarge,
                color = colors.primaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(target.category.label, colors.mutedText, showDot = false)
                StatusPill(FormatUtils.formatBytes(target.sizeBytes), colors.mutedText, showDot = false)
                if (target.sha256.isNotBlank()) {
                    StatusPill("SHA-256 ${target.sha256.take(8)}", colors.statusSuccess, showDot = false)
                }
            }

            // Content preview area
            when {
                target.category == FileCategory.PHOTO && resolvedUri != null -> {
                    AsyncImage(
                        model = resolvedUri,
                        contentDescription = "Preview of ${target.name}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.secondaryBg)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp)),
                    )
                }
                textSnippet != null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.secondaryBg)
                            .border(1.dp, colors.border, RoundedCornerShape(10.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    ) {
                        Text(
                            text = textSnippet.orEmpty(),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = colors.primaryText,
                        )
                    }
                    if (textTruncated) {
                        Text(
                            "Showing first 64 KB only to keep memory usage low.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText,
                        )
                    }
                }
                target.category == FileCategory.APK -> {
                    ShareAnyCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Android package file. SHARE ANY never auto-installs or executes APKs. Only open this file if you trust the sender and verified its SHA-256 hash.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
                target.category == FileCategory.VIDEO || target.category == FileCategory.MUSIC -> {
                    ShareAnyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (target.category == FileCategory.VIDEO) Icons.Outlined.VideoFile else Icons.Outlined.AudioFile,
                                contentDescription = null,
                                tint = colors.secondaryText,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Tap Open Externally below to play this media file safely in your preferred player app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
                else -> {
                    ShareAnyCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = colors.secondaryText, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Binary or document preview is not rendered inline. Verify the checksum before opening externally.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.secondaryText,
                            )
                        }
                    }
                }
            }

            if (target.sha256.isNotBlank()) {
                Text(
                    "Full SHA-256: ${target.sha256}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = colors.mutedText,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ShareAnySecondaryButton(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                ShareAnyPrimaryButton(
                    text = "Open Externally",
                    icon = Icons.AutoMirrored.Outlined.OpenInNew,
                    enabled = target.localPath.isNotBlank() || target.contentUri != null,
                    onClick = {
                        val opened = openExternallyWithConsent(context, target)
                        if (!opened) onStatusNotice("No compatible app found or file is no longer on device.")
                    },
                    modifier = Modifier.weight(1.3f),
                )
            }
        }
    }
}

private fun openExternallyWithConsent(context: Context, target: PreviewTarget): Boolean = runCatching {
    val uri = when {
        target.localPath.isNotBlank() && File(target.localPath).exists() -> {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(target.localPath))
        }
        target.contentUri != null -> target.contentUri
        else -> return false
    }
    val ext = target.name.substringAfterLast('.', "").lowercase()
    val mime = target.mimeType.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        ?: "*/*"
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mime)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Open ${target.name}"))
    true
}.getOrDefault(false)
