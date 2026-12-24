package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FormatUtils
import com.example.transfer.apps.ApkExportFormat
import com.example.transfer.apps.ApkExportResult
import com.example.transfer.apps.InstalledAppEntry
import com.example.transfer.apps.InstalledAppsExporter
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ShareAnyCard
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.theme.ShareAnyTokens
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AppsShareScreen(
    onBack: () -> Unit,
    onQueueExportedFile: (ApkExportResult, InstalledAppEntry) -> Unit,
) {
    val context = LocalContext.current
    val colors = ShareAnyTokens.colors
    val scope = rememberCoroutineScope()

    var includeSystem by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var exportError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(includeSystem) {
        loading = true
        apps = InstalledAppsExporter.loadInstalledApps(context, includeSystemApps = includeSystem)
        loading = false
    }

    val filtered = remember(apps, search) {
        if (search.isBlank()) apps
        else apps.filter {
            it.appName.contains(search, ignoreCase = true) ||
                it.packageName.contains(search, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.mainBg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = colors.primaryText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Installed Apps", style = MaterialTheme.typography.headlineSmall, color = colors.primaryText)
                Text("Export APK, Split APK (.zip), or XAPK untouched", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                ShareAnyCard {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.mutedText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Exports preserve original signatures untouched. Android restricts access to protected/system packages. Exported APKs are never auto-executed and require install permission on the receiver.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Search app name or package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("apps_search_input"),
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${filtered.size} visible app${if (filtered.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Show system apps", style = MaterialTheme.typography.bodySmall, color = colors.secondaryText)
                        Spacer(Modifier.width(8.dp))
                        Switch(checked = includeSystem, onCheckedChange = { includeSystem = it })
                    }
                }
            }

            if (loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(strokeWidth = 2.dp)
                    }
                }
            } else if (filtered.isEmpty()) {
                item {
                    ShareAnyCard {
                        EmptyStateView(
                            icon = Icons.Outlined.Android,
                            title = "No matching apps found",
                            subtitle = "Android package visibility exposes launcher apps only without broad QUERY_ALL_PACKAGES.",
                        )
                    }
                }
            } else {
                items(filtered, key = { it.packageName }) { app ->
                    ShareAnyCard(onClick = {
                        exportError = null
                        selectedApp = app
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIconPreview(app)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.appName, style = MaterialTheme.typography.titleSmall, color = colors.primaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = colors.mutedText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    StatusPill("v${app.versionName}", colors.mutedText, showDot = false)
                                    StatusPill(FormatUtils.formatBytes(app.totalSizeBytes), colors.mutedText, showDot = false)
                                    StatusPill(
                                        if (app.hasSplits) "Split (${app.splitApkPaths.size + 1})" else "Single APK",
                                        if (app.hasSplits) colors.statusActive else colors.statusSuccess,
                                        showDot = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    selectedApp?.let { app ->
        var format by remember(app.packageName) {
            mutableStateOf(if (app.hasSplits) ApkExportFormat.XAPK else ApkExportFormat.STANDARD_APK)
        }
        ModalBottomSheet(
            onDismissRequest = { if (!exporting) selectedApp = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.cardBg,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIconPreview(app)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(app.appName, style = MaterialTheme.typography.titleLarge, color = colors.primaryText)
                        Text("${app.packageName} · v${app.versionName} (${app.versionCode})", style = MaterialTheme.typography.labelSmall, color = colors.mutedText)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(if (app.systemApp) "System app" else "User app", colors.mutedText, showDot = false)
                    StatusPill(app.packageTypeLabel, if (app.hasSplits) colors.statusActive else colors.statusSuccess, showDot = false)
                    StatusPill(FormatUtils.formatBytes(app.totalSizeBytes), colors.mutedText, showDot = false)
                }

                if (!app.readable) {
                    Text(
                        "Android restricts direct read access to this package. It cannot be exported.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.statusError,
                    )
                } else {
                    Text("Export format", style = MaterialTheme.typography.labelMedium, color = colors.secondaryText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ApkExportFormat.entries.forEach { opt ->
                            val allowed = !(app.hasSplits && opt == ApkExportFormat.STANDARD_APK)
                            FilterChip(
                                selected = format == opt,
                                onClick = { if (allowed) format = opt },
                                enabled = allowed,
                                label = { Text(opt.label) },
                            )
                        }
                    }
                    if (app.hasSplits) {
                        Text(
                            "This app includes ${app.splitApkPaths.size} split APK(s). Standard single-APK export is disabled so ABI, language, and density splits stay intact.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.secondaryText,
                        )
                    }
                }

                if (!exportError.isNullOrBlank()) {
                    Text(exportError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = colors.statusError)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShareAnySecondaryButton(
                        text = "Close",
                        enabled = !exporting,
                        onClick = { selectedApp = null },
                        modifier = Modifier.weight(1f),
                    )
                    ShareAnyPrimaryButton(
                        text = "Export & Share",
                        icon = Icons.Outlined.Send,
                        enabled = app.readable && !exporting,
                        loading = exporting,
                        onClick = {
                            exportError = null
                            exporting = true
                            scope.launch {
                                val res = InstalledAppsExporter.exportApp(context, app, format)
                                exporting = false
                                res.onSuccess { exported ->
                                    selectedApp = null
                                    onQueueExportedFile(exported, app)
                                }.onFailure { err ->
                                    exportError = err.message ?: "Export failed."
                                }
                            }
                        },
                        modifier = Modifier.weight(1.4f).testTag("export_apk_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIconPreview(app: InstalledAppEntry) {
    val colors = ShareAnyTokens.colors
    val bmp = remember(app.packageName) {
        app.icon?.let { drawable ->
            runCatching {
                val w = 96
                val h = 96
                val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(b)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                b
            }.getOrNull()
        }
    }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(colors.secondaryBg)
            .border(1.dp, colors.border, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "${app.appName} icon",
                modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
            )
        } else {
            Icon(Icons.Outlined.Android, contentDescription = null, tint = colors.mutedText, modifier = Modifier.size(22.dp))
        }
    }
}
