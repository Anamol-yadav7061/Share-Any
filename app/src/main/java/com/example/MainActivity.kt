package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.ThemePreferences
import com.example.core.configureAppCheck
import com.example.ui.components.QrScannerSheet
import com.example.ui.components.ShareAnyBrandHeader
import com.example.ui.components.ShareAnyButtonShape
import com.example.ui.components.ShareAnyGhostButton
import com.example.ui.components.ShareAnyLogoBadge
import com.example.ui.components.ShareAnyPrimaryButton
import com.example.ui.components.ShareAnySecondaryButton
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AppsShareScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HistoryClipboardScreen
import com.example.ui.screens.InboxToolsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PrivacyDiagnosticsScreen
import com.example.ui.screens.QrConnectScreen
import com.example.ui.screens.ReceiveScreen
import com.example.ui.screens.SendTransferScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransferProgressScreen
import com.example.ui.screens.signOutShareAny
import com.example.ui.theme.ShareAnyTheme
import com.example.ui.theme.ShareAnyTokens
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.ShareAnyViewModel
import com.example.ui.viewmodel.StreamUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class AppRoute(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Outlined.Home),
    SEND("Send Files", Icons.Outlined.Upload),
    RECEIVE("Receive Files", Icons.Outlined.Download),
    DEVICES("Devices", Icons.Outlined.Devices),
    QR_CONNECT("QR Connect", Icons.Outlined.QrCode2),
    SHARE_LINK("Share Link", Icons.Outlined.Link),
    APPS("Apps", Icons.Outlined.Android),
    INBOX("Inbox", Icons.Outlined.Inbox),
    FAVORITES("Favorites", Icons.Outlined.StarOutline),
    ACTIVITY("History", Icons.Outlined.History),
    NOTIFICATIONS("Notifications", Icons.Outlined.Notifications),
    PROGRESS("Progress", Icons.Outlined.Upload),
    PRIVACY("Privacy", Icons.Outlined.Security),
    SETTINGS("Settings", Icons.Outlined.Settings),
    ABOUT("About", Icons.Outlined.Info),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember { ThemePreferences(context.applicationContext) }
            val localSettings by prefs.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.core.LocalSettings(),
            )
            val scope = rememberCoroutineScope()

            ShareAnyTheme(themeMode = localSettings.themeMode) {
                ShareAnyRoot(
                    themeMode = localSettings.themeMode,
                    onSelectTheme = { mode -> scope.launch { prefs.setThemeMode(mode) } },
                )
            }
        }
    }
}

@Composable
private fun ShareAnyRoot(
    themeMode: ThemeMode,
    onSelectTheme: (ThemeMode) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showOptionalSignIn by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) showOptionalSignIn = false
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (showOptionalSignIn) {
        BackHandler { showOptionalSignIn = false }
        AuthScreen(
            themeMode = themeMode,
            onSelectTheme = onSelectTheme,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
                showOptionalSignIn = false
            },
            onContinueAsGuest = { showOptionalSignIn = false },
        )
    } else {
        val uidKey = currentUser?.uid ?: "guest"
        key(uidKey) {
            ShareAnyShell(
                uid = uidKey,
                isGuestMode = currentUser == null,
                userEmail = currentUser?.email.orEmpty(),
                userName = currentUser?.displayName.orEmpty(),
                onRequestSignIn = { showOptionalSignIn = true },
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun ShareAnyShell(
    uid: String,
    isGuestMode: Boolean,
    userEmail: String,
    userName: String,
    onRequestSignIn: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext as android.app.Application
    val viewModel: ShareAnyViewModel = viewModel(
        key = uid,
        factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application),
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val serverState by viewModel.serverState.collectAsStateWithLifecycle()
    val selectedFiles by viewModel.selectedFiles.collectAsStateWithLifecycle()
    val nsdDevices by viewModel.nsdDevices.collectAsStateWithLifecycle()
    val nsdStatus by viewModel.nsdStatus.collectAsStateWithLifecycle()
    val wifiDirectPeers by viewModel.wifiDirectPeers.collectAsStateWithLifecycle()
    val wifiDirectStatus by viewModel.wifiDirectStatus.collectAsStateWithLifecycle()
    val onlineJob by viewModel.onlineJob.collectAsStateWithLifecycle()
    val transfersState by viewModel.transfersState.collectAsStateWithLifecycle()
    val clipsState by viewModel.clipsState.collectAsStateWithLifecycle()
    val sharesState by viewModel.sharesState.collectAsStateWithLifecycle()
    val scheduledTransfers by viewModel.scheduledTransfers.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val diagnosticsReport by viewModel.diagnosticsReport.collectAsStateWithLifecycle()
    val pairingPin by viewModel.pairingPin.collectAsStateWithLifecycle()
    val localAddresses by viewModel.localAddresses.collectAsStateWithLifecycle()
    val networkRecommendation by viewModel.networkRecommendation.collectAsStateWithLifecycle()
    val storageStatus by viewModel.storageStatus.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val usageReport by viewModel.usageReport.collectAsStateWithLifecycle()
    val inboxItems by viewModel.inboxItems.collectAsStateWithLifecycle()
    val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
    val watchFolders by viewModel.watchFolders.collectAsStateWithLifecycle()
    val favoriteDevices by viewModel.favoriteDevices.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val pairingTicket by viewModel.pairingTicket.collectAsStateWithLifecycle()
    val pendingPairingRequest by viewModel.pendingPairingRequest.collectAsStateWithLifecycle()
    val tempCleanupSummary by viewModel.tempCleanupSummary.collectAsStateWithLifecycle()
    val archiveStatus by viewModel.archiveStatus.collectAsStateWithLifecycle()
    val pendingScanUrl by viewModel.pendingScanUrl.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(AppRoute.HOME) }
    var sendOfflineDefault by remember { mutableStateOf(true) }
    var activityInitialTab by remember { mutableIntStateOf(0) }
    var inboxInitialTab by remember { mutableIntStateOf(0) }
    var privacyInitialTab by remember { mutableIntStateOf(0) }
    var showQrScanner by remember { mutableStateOf(false) }

    val pendingInboxCount = remember(inboxItems) { inboxItems.count { it.status == "Pending" } }
    val unreadNotificationCount = remember(notifications) { notifications.count { !it.read } }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val colors = ShareAnyTokens.colors

    // Universal Android Share Sheet intents (ACTION_SEND / ACTION_SEND_MULTIPLE)
    LaunchedEffect(Unit) {
        val intent = (context as? Activity)?.intent ?: return@LaunchedEffect
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val streamUri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (streamUri != null) {
                    viewModel.addFiles(listOf(streamUri))
                    sendOfflineDefault = true
                    currentRoute = AppRoute.SEND
                    intent.action = null
                } else if (!sharedText.isNullOrBlank()) {
                    viewModel.saveClipboardItem("Shared text", sharedText)
                    activityInitialTab = 1
                    currentRoute = AppRoute.ACTIVITY
                    intent.action = null
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val streamUris = IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                if (!streamUris.isNullOrEmpty()) {
                    viewModel.addFiles(streamUris)
                    sendOfflineDefault = true
                    currentRoute = AppRoute.SEND
                    intent.action = null
                }
            }
        }
    }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    if (currentRoute != AppRoute.HOME) {
        BackHandler { currentRoute = AppRoute.HOME }
    }

    // Confirmed Mobile Bottom Navigation Tabs matching Reference Image 3: Home / History / Devices / Settings
    val mobileBottomTabs = listOf(
        AppRoute.HOME,
        AppRoute.ACTIVITY,
        AppRoute.DEVICES,
        AppRoute.SETTINGS,
    )

    val railTabs = listOf(
        AppRoute.HOME,
        AppRoute.SEND,
        AppRoute.RECEIVE,
        AppRoute.DEVICES,
        AppRoute.ACTIVITY,
        AppRoute.FAVORITES,
        AppRoute.SETTINGS,
    )

    val desktopPrimaryNav = listOf(
        AppRoute.HOME,
        AppRoute.SEND,
        AppRoute.RECEIVE,
        AppRoute.DEVICES,
        AppRoute.QR_CONNECT,
        AppRoute.SHARE_LINK,
        AppRoute.APPS,
        AppRoute.INBOX,
        AppRoute.FAVORITES,
        AppRoute.ACTIVITY,
        AppRoute.NOTIFICATIONS,
    )

    val navigateTo: (AppRoute) -> Unit = { route ->
        when (route) {
            AppRoute.SHARE_LINK -> {
                sendOfflineDefault = false
                currentRoute = AppRoute.SEND
            }
            AppRoute.SEND -> {
                sendOfflineDefault = true
                currentRoute = AppRoute.SEND
            }
            else -> currentRoute = route
        }
    }

    // Hardware Keyboard Shortcuts (Tablets / Foldables / Chromebooks / Desktop parity)
    val shortcutModifier = Modifier.onPreviewKeyEvent { ev ->
        if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        val mod = ev.isCtrlPressed || ev.isMetaPressed
        when {
            ev.key == Key.Escape -> when {
                showQrScanner -> { showQrScanner = false; true }
                currentRoute != AppRoute.HOME -> { currentRoute = AppRoute.HOME; true }
                else -> false
            }
            mod && ev.key == Key.One -> { currentRoute = AppRoute.HOME; true }
            mod && ev.key == Key.S -> { sendOfflineDefault = true; currentRoute = AppRoute.SEND; true }
            mod && ev.key == Key.R -> { currentRoute = AppRoute.RECEIVE; true }
            mod && ev.key == Key.H -> { activityInitialTab = 0; currentRoute = AppRoute.ACTIVITY; true }
            mod && ev.key == Key.I -> { inboxInitialTab = 0; currentRoute = AppRoute.INBOX; true }
            mod && ev.key == Key.B -> { activityInitialTab = 1; currentRoute = AppRoute.ACTIVITY; true }
            mod && ev.key == Key.P -> { privacyInitialTab = 0; currentRoute = AppRoute.PRIVACY; true }
            mod && ev.key == Key.Comma -> { currentRoute = AppRoute.SETTINGS; true }
            mod && ev.key == Key.K -> { showQrScanner = true; true }
            else -> false
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .then(shortcutModifier)
            .focusable(),
    ) {
        val useDesktopSidebar = maxWidth >= 840.dp
        val useRail = !useDesktopSidebar && maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.mainBg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useDesktopSidebar && !useRail) {
                    Column {
                        HorizontalDivider(color = colors.border, thickness = 1.dp)
                        NavigationBar(
                            containerColor = colors.sidebarBg,
                            tonalElevation = 0.dp,
                        ) {
                            mobileBottomTabs.forEach { tab ->
                                val selected = currentRoute == tab ||
                                    (tab == AppRoute.HOME && currentRoute == AppRoute.PROGRESS)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = if (colors.isDark) colors.primaryText else colors.accent,
                                        selectedTextColor = if (colors.isDark) colors.primaryText else colors.accent,
                                        indicatorColor = if (colors.isDark) colors.elevatedBg else colors.accentContainer,
                                        unselectedIconColor = colors.mutedText,
                                        unselectedTextColor = colors.mutedText,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useDesktopSidebar) {
                    DesktopSidebar(
                        currentRoute = currentRoute,
                        sendOfflineDefault = sendOfflineDefault,
                        primaryItems = desktopPrimaryNav,
                        pendingInboxCount = pendingInboxCount,
                        unreadNotificationCount = unreadNotificationCount,
                        serverRunning = serverState.running,
                        onSelectRoute = navigateTo,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(colors.border),
                    )
                } else if (useRail) {
                    NavigationRail(
                        containerColor = colors.sidebarBg,
                        header = {
                            Box(modifier = Modifier.padding(vertical = 8.dp)) {
                                ShareAnyLogoBadge(badgeSize = 36.dp)
                            }
                        },
                    ) {
                        railTabs.forEach { tab ->
                            val selected = currentRoute == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = if (colors.isDark) colors.primaryText else colors.accent,
                                    selectedTextColor = if (colors.isDark) colors.primaryText else colors.accent,
                                    indicatorColor = if (colors.isDark) colors.elevatedBg else colors.accentContainer,
                                    unselectedIconColor = colors.mutedText,
                                    unselectedTextColor = colors.mutedText,
                                ),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp)
                            .background(colors.border),
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(150)) togetherWith fadeOut(animationSpec = tween(90))
                        },
                        label = "routeTransition",
                    ) { route ->
                        when (route) {
                            AppRoute.HOME -> DashboardScreen(
                                settings = settings,
                                serverState = serverState,
                                onlineJob = onlineJob,
                                localAddresses = localAddresses,
                                networkRecommendation = networkRecommendation,
                                storageStatus = storageStatus,
                                analytics = analyticsSummary,
                                usageReport = usageReport,
                                nsdDevices = nsdDevices,
                                transfersState = transfersState,
                                queuedCount = selectedFiles.size,
                                pendingInboxCount = pendingInboxCount,
                                unreadNotificationCount = unreadNotificationCount,
                                pairingPin = pairingPin,
                                isGuestMode = isGuestMode,
                                onToggleQuickTheme = viewModel::toggleQuickTheme,
                                onNavigateSend = { offline ->
                                    sendOfflineDefault = offline
                                    currentRoute = AppRoute.SEND
                                },
                                onNavigateReceive = { currentRoute = AppRoute.RECEIVE },
                                onNavigateDevices = { currentRoute = AppRoute.DEVICES },
                                onNavigateQrConnect = { currentRoute = AppRoute.QR_CONNECT },
                                onOpenQrScanner = { showQrScanner = true },
                                onNavigateApps = { currentRoute = AppRoute.APPS },
                                onNavigateClipboard = {
                                    activityInitialTab = 1
                                    currentRoute = AppRoute.ACTIVITY
                                },
                                onNavigateInbox = {
                                    inboxInitialTab = 0
                                    currentRoute = AppRoute.INBOX
                                },
                                onNavigateHistory = {
                                    activityInitialTab = 0
                                    currentRoute = AppRoute.ACTIVITY
                                },
                                onNavigateProgress = { currentRoute = AppRoute.PROGRESS },
                                onNavigateNotifications = { currentRoute = AppRoute.NOTIFICATIONS },
                                onNavigateReports = {
                                    privacyInitialTab = 1
                                    currentRoute = AppRoute.PRIVACY
                                },
                                onNavigatePrivacy = {
                                    privacyInitialTab = 0
                                    currentRoute = AppRoute.PRIVACY
                                },
                                onNavigateSettings = { currentRoute = AppRoute.SETTINGS },
                            )

                            AppRoute.SEND, AppRoute.SHARE_LINK -> SendTransferScreen(
                                initialOfflineMode = sendOfflineDefault,
                                settings = settings,
                                selectedFiles = selectedFiles,
                                serverState = serverState,
                                onlineJob = onlineJob,
                                nsdDevices = nsdDevices,
                                scheduledTransfers = scheduledTransfers,
                                onAddFiles = viewModel::addFiles,
                                onAddFolder = viewModel::addFolderTree,
                                onRemoveFile = viewModel::removeFile,
                                onClearFiles = viewModel::clearFiles,
                                onStartOffline = viewModel::startOfflineSession,
                                onStopOffline = viewModel::stopOfflineSession,
                                onCancelOfflineTransfer = viewModel::cancelOfflineTransfer,
                                onUploadOnline = viewModel::uploadFirstFileOnline,
                                onCancelOnline = viewModel::cancelOnlineJob,
                                onScheduleQueue = viewModel::scheduleCurrentQueue,
                                onCancelScheduled = viewModel::cancelScheduledTransfer,
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                                onCopiedNotice = { viewModel.showBanner("Link copied to clipboard.") },
                                onStatusNotice = viewModel::showBanner,
                            )

                            AppRoute.RECEIVE -> ReceiveScreen(
                                settings = settings,
                                serverState = serverState,
                                pairingPin = pairingPin,
                                pendingInboxCount = pendingInboxCount,
                                storageStatus = storageStatus,
                                nsdDevices = nsdDevices,
                                nsdStatus = nsdStatus,
                                wifiDirectPeers = wifiDirectPeers,
                                wifiDirectStatus = wifiDirectStatus,
                                wifiDirectSupported = viewModel.wifiDirect.isSupported,
                                wifiDirectPermission = viewModel.wifiDirect.requiredPermission,
                                onlineJob = onlineJob,
                                pendingScanUrl = pendingScanUrl,
                                checkDuplicate = viewModel::duplicateExistsForFileName,
                                onConsumeScanUrl = { viewModel.setPendingScanUrl("") },
                                onStartReceiveServer = {
                                    viewModel.startOfflineSession(
                                        expiryMinutes = settings.defaultExpiryMinutes,
                                        downloadLimit = 0,
                                        passcode = "",
                                        allowBrowserUpload = settings.guestReceiveMode,
                                    )
                                },
                                onStopReceiveServer = viewModel::stopOfflineSession,
                                onSaveDropzonePolicy = viewModel::saveDropzonePolicy,
                                onOpenInbox = {
                                    inboxInitialTab = 0
                                    currentRoute = AppRoute.INBOX
                                },
                                onStartDiscovery = viewModel::startNearbyDiscovery,
                                onStopDiscovery = viewModel::stopNearbyDiscovery,
                                onStartWifiDirect = viewModel::startWifiDirectScan,
                                onOpenQrScanner = { showQrScanner = true },
                                onDownloadUrl = { url -> viewModel.downloadFromUrl(url, resume = false) },
                                onResumeDownload = viewModel::resumeLastDownload,
                                onCancelDownload = viewModel::cancelOnlineJob,
                                onCopiedNotice = { viewModel.showBanner("Link copied.") },
                            )

                            AppRoute.DEVICES -> DevicesScreen(
                                serverState = serverState,
                                nsdDevices = nsdDevices,
                                nsdStatus = nsdStatus,
                                wifiDirectPeers = wifiDirectPeers,
                                wifiDirectStatus = wifiDirectStatus,
                                wifiDirectSupported = viewModel.wifiDirect.isSupported,
                                wifiDirectPermission = viewModel.wifiDirect.requiredPermission,
                                pairedDevices = pairedDevices,
                                pairingTicket = pairingTicket,
                                favoriteDevices = favoriteDevices,
                                onStartDiscovery = viewModel::startNearbyDiscovery,
                                onStopDiscovery = viewModel::stopNearbyDiscovery,
                                onStartWifiDirect = viewModel::startWifiDirectScan,
                                onOpenQrConnect = { currentRoute = AppRoute.QR_CONNECT },
                                onOpenQrScanner = { showQrScanner = true },
                                onConnectUrl = { url ->
                                    viewModel.setPendingScanUrl(url)
                                    currentRoute = AppRoute.RECEIVE
                                },
                                onGeneratePairingTicket = viewModel::generateOneTimePairingTicket,
                                onRevokePairingTicket = viewModel::revokeOneTimePairingTicket,
                                onTogglePairedRemote = viewModel::togglePairedRemoteControl,
                                onRevokePairedDevice = viewModel::revokePairedDevice,
                                onToggleFavoriteDevice = viewModel::toggleFavoriteDevice,
                                onOpenSend = {
                                    sendOfflineDefault = true
                                    currentRoute = AppRoute.SEND
                                },
                            )

                            AppRoute.QR_CONNECT -> QrConnectScreen(
                                serverState = serverState,
                                pairingTicket = pairingTicket,
                                pairingPin = pairingPin,
                                onStartServer = {
                                    viewModel.startOfflineSession(
                                        expiryMinutes = settings.defaultExpiryMinutes,
                                        downloadLimit = 0,
                                        passcode = "",
                                        allowBrowserUpload = settings.guestReceiveMode,
                                    )
                                },
                                onGeneratePairingTicket = viewModel::generateOneTimePairingTicket,
                                onOpenQrScanner = { showQrScanner = true },
                                onCopiedNotice = viewModel::showBanner,
                                onBack = { currentRoute = AppRoute.HOME },
                            )

                            AppRoute.PROGRESS -> TransferProgressScreen(
                                serverState = serverState,
                                onlineJob = onlineJob,
                                onCancelOfflineTransfer = viewModel::cancelOfflineTransfer,
                                onCancelOnlineJob = viewModel::cancelOnlineJob,
                                onOpenSend = {
                                    sendOfflineDefault = true
                                    currentRoute = AppRoute.SEND
                                },
                                onBack = { currentRoute = AppRoute.HOME },
                            )

                            AppRoute.ACTIVITY -> HistoryClipboardScreen(
                                initialTab = activityInitialTab,
                                transfersState = transfersState,
                                clipsState = clipsState,
                                lanClipboardSyncEnabled = settings.lanClipboardSyncEnabled,
                                onToggleLanClipboardSync = viewModel::setLanClipboardSync,
                                onToggleTransferFavorite = viewModel::toggleTransferFavorite,
                                onDeleteTransfer = viewModel::deleteTransfer,
                                onAddClip = viewModel::saveClipboardItem,
                                onToggleClipFavorite = viewModel::toggleClipFavorite,
                                onDeleteClip = viewModel::deleteClip,
                                onCopiedNotice = viewModel::showBanner,
                            )

                            AppRoute.FAVORITES -> FavoritesScreen(
                                transfersState = transfersState,
                                clipsState = clipsState,
                                favoriteDevices = favoriteDevices,
                                onToggleTransferFavorite = viewModel::toggleTransferFavorite,
                                onToggleClipFavorite = viewModel::toggleClipFavorite,
                                onRemoveFavoriteDevice = viewModel::removeFavoriteDevice,
                                onCopiedNotice = viewModel::showBanner,
                            )

                            AppRoute.NOTIFICATIONS -> NotificationsScreen(
                                notifications = notifications,
                                profile = settings.notificationProfile,
                                pendingInboxCount = pendingInboxCount,
                                onMarkAllRead = viewModel::markAllNotificationsRead,
                                onClearAll = viewModel::clearNotifications,
                                onOpenInbox = {
                                    inboxInitialTab = 0
                                    currentRoute = AppRoute.INBOX
                                },
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                            )

                            AppRoute.INBOX -> InboxToolsScreen(
                                initialTab = inboxInitialTab,
                                approvalRule = settings.receiverApprovalRule,
                                inboxItems = inboxItems,
                                watchFolders = watchFolders,
                                queuedCount = selectedFiles.size,
                                archiveStatus = archiveStatus,
                                onApproveInbox = viewModel::approveInboxItem,
                                onRejectInbox = viewModel::rejectInboxItem,
                                onAddWatchFolder = viewModel::addWatchFolder,
                                onScanWatchFolder = { id -> viewModel.scanWatchFolder(id, silent = false) },
                                onToggleWatchFolderAuto = viewModel::toggleWatchFolderAuto,
                                onRemoveWatchFolder = viewModel::removeWatchFolder,
                                onCreateArchiveFromQueue = viewModel::createArchiveFromQueue,
                                onExtractArchiveUri = viewModel::extractArchiveSafely,
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                                onStatusNotice = viewModel::showBanner,
                            )

                            AppRoute.APPS -> AppsShareScreen(
                                onBack = { currentRoute = AppRoute.HOME },
                                onQueueExportedFile = { exported, app ->
                                    viewModel.queueExportedApp(exported, app)
                                    sendOfflineDefault = true
                                    currentRoute = AppRoute.SEND
                                },
                            )

                            AppRoute.PRIVACY -> PrivacyDiagnosticsScreen(
                                initialTab = privacyInitialTab,
                                isGuestMode = isGuestMode,
                                guestDeviceId = settings.guestDeviceId,
                                guestSessionId = settings.guestSessionId,
                                userEmail = userEmail,
                                serverState = serverState,
                                shareSessions = (sharesState as? StreamUiState.Success)?.data.orEmpty(),
                                pairedDevices = pairedDevices,
                                pairingTicket = pairingTicket,
                                usageReport = usageReport,
                                networkRecommendation = networkRecommendation,
                                storageStatus = storageStatus,
                                diagnosticsReport = diagnosticsReport,
                                logs = diagnosticLogs,
                                onBack = { currentRoute = AppRoute.HOME },
                                onRotateSession = viewModel::rotateGuestSession,
                                onGeneratePairingTicket = viewModel::generateOneTimePairingTicket,
                                onRevokePairingTicket = viewModel::revokeOneTimePairingTicket,
                                onTogglePairedRemote = viewModel::togglePairedRemoteControl,
                                onRevokePairedDevice = viewModel::revokePairedDevice,
                                onRevokeAllPaired = viewModel::revokeAllPairedDevices,
                                onStopServer = viewModel::stopOfflineSession,
                                onRevokeShare = viewModel::revokeShareSession,
                                onOpenHistory = {
                                    activityInitialTab = 0
                                    currentRoute = AppRoute.ACTIVITY
                                },
                                onClearGuestHistory = viewModel::clearGuestHistory,
                                onRequestSignIn = onRequestSignIn,
                                onRunDiagnostics = viewModel::runConnectionTest,
                                onBuildSafeReport = viewModel::buildSanitizedDiagnosticReport,
                                onExportSafeReportUri = viewModel::exportSanitizedReportFile,
                                onClearLogs = viewModel::clearDiagnosticLogs,
                                onCopiedNotice = viewModel::showBanner,
                            )

                            AppRoute.SETTINGS -> SettingsScreen(
                                settings = settings,
                                networkRecommendation = networkRecommendation,
                                storageStatus = storageStatus,
                                tempCleanupSummary = tempCleanupSummary,
                                isGuestMode = isGuestMode,
                                userEmail = userEmail,
                                userName = userName,
                                onSelectTheme = viewModel::setThemeMode,
                                onSaveDeviceName = viewModel::updateDeviceName,
                                onSaveEndpoint = viewModel::updateOnlineEndpoint,
                                onSaveDefaults = viewModel::updateSecurityDefaults,
                                onSaveAdvancedPrefs = viewModel::saveAdvancedPrefs,
                                onSelectApprovalRule = viewModel::setReceiverApprovalRule,
                                onSelectNotificationProfile = viewModel::setNotificationProfile,
                                onSelectTempCleanupRetention = viewModel::setTempCleanupRetention,
                                onRunTempCleanupNow = { viewModel.runTempCleanup(manualAll = true) },
                                onAddTrustedDevice = viewModel::addTrustedDevice,
                                onRemoveTrustedDevice = viewModel::removeTrustedDevice,
                                onRefreshDiagnostics = viewModel::refreshNetworkInfo,
                                onOpenPrivacyDiagnostics = {
                                    privacyInitialTab = 0
                                    currentRoute = AppRoute.PRIVACY
                                },
                                onOpenAbout = { currentRoute = AppRoute.ABOUT },
                                onRequestSignIn = onRequestSignIn,
                                onSignOut = {
                                    viewModel.stopOfflineSession()
                                    signOutShareAny(credentialManager, scope, onSignedOut)
                                },
                            )

                            AppRoute.ABOUT -> AboutScreen(
                                onOpenPrivacy = {
                                    privacyInitialTab = 0
                                    currentRoute = AppRoute.PRIVACY
                                },
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                            )
                        }
                    }
                }
            }
        }
    }

    // Global One-Time Pairing Explicit Approval Dialog
    pendingPairingRequest?.let { (remoteName, _) ->
        AlertDialog(
            onDismissRequest = viewModel::declinePendingPairing,
            containerColor = colors.cardBg,
            title = { Text("Approve Device Pairing?", color = colors.primaryText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "\"$remoteName\" submitted a valid one-time pairing code. Choose whether to pair this device and whether to grant remote transfer control.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText,
                    )
                    ShareAnyPrimaryButton(
                        text = "Pair + Allow Remote Control",
                        onClick = { viewModel.approvePendingPairing(grantRemoteControl = true) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    ShareAnySecondaryButton(
                        text = "Pair Only (No Remote Control)",
                        onClick = { viewModel.approvePendingPairing(grantRemoteControl = false) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                ShareAnyGhostButton(text = "Decline", onClick = viewModel::declinePendingPairing)
            },
        )
    }

    if (showQrScanner) {
        QrScannerSheet(
            onQrDecoded = { url ->
                viewModel.setPendingScanUrl(url)
                currentRoute = AppRoute.RECEIVE
                viewModel.showBanner("Scanned transfer link.")
            },
            onDismiss = { showQrScanner = false },
        )
    }
}

@Composable
private fun DesktopSidebar(
    currentRoute: AppRoute,
    sendOfflineDefault: Boolean,
    primaryItems: List<AppRoute>,
    pendingInboxCount: Int,
    unreadNotificationCount: Int,
    serverRunning: Boolean,
    onSelectRoute: (AppRoute) -> Unit,
) {
    val colors = ShareAnyTokens.colors
    Column(
        modifier = Modifier
            .width(226.dp)
            .fillMaxHeight()
            .background(colors.sidebarBg)
            .padding(horizontal = 12.dp, vertical = 16.dp),
    ) {
        ShareAnyBrandHeader(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            primaryItems.forEach { item ->
                val selected = when (item) {
                    AppRoute.SHARE_LINK -> currentRoute == AppRoute.SEND && !sendOfflineDefault
                    AppRoute.SEND -> currentRoute == AppRoute.SEND && sendOfflineDefault
                    else -> currentRoute == item
                }
                val badge = when (item) {
                    AppRoute.INBOX -> pendingInboxCount
                    AppRoute.NOTIFICATIONS -> unreadNotificationCount
                    else -> 0
                }
                SidebarItemRow(
                    route = item,
                    selected = selected,
                    badgeCount = badge,
                    onClick = { onSelectRoute(item) },
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.border, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))
            SidebarItemRow(
                route = AppRoute.SETTINGS,
                selected = currentRoute == AppRoute.SETTINGS,
                badgeCount = 0,
                onClick = { onSelectRoute(AppRoute.SETTINGS) },
            )
            SidebarItemRow(
                route = AppRoute.ABOUT,
                selected = currentRoute == AppRoute.ABOUT,
                badgeCount = 0,
                onClick = { onSelectRoute(AppRoute.ABOUT) },
            )
        }

        Spacer(Modifier.height(10.dp))
        // Bottom Status Pill Card matching Reference Sidebar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ShareAnyButtonShape)
                .background(colors.cardBg)
                .border(1.dp, colors.border, ShareAnyButtonShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (serverRunning) colors.statusSuccess else colors.mutedText),
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = if (serverRunning) "Online" else "Standby",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primaryText,
                )
                Text(
                    text = "Ready to share",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText,
                )
            }
        }
    }
}

@Composable
private fun SidebarItemRow(
    route: AppRoute,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
) {
    val colors = ShareAnyTokens.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()

    val bg by animateColorAsState(
        targetValue = when {
            selected -> if (colors.isDark) colors.elevatedBg else colors.accentContainer
            hovered -> colors.cardBg
            else -> Color.Transparent
        },
        animationSpec = tween(120),
        label = "sidebarRowBg",
    )
    val contentTint = when {
        selected -> if (colors.isDark) colors.primaryText else colors.accent
        hovered -> colors.primaryText
        else -> colors.secondaryText
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(ShareAnyButtonShape)
            .background(bg)
            .hoverable(interaction)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(if (colors.isDark) colors.primaryText else colors.accent),
            )
            Spacer(Modifier.width(8.dp))
        }
        Icon(
            imageVector = route.icon,
            contentDescription = route.label,
            tint = contentTint,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = route.label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = contentTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (badgeCount > 0) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accent)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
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
