package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DiagnosticRedactor
import com.example.core.FormatUtils
import com.example.core.LocalSettings
import com.example.core.NetworkDiagnostics
import com.example.core.NetworkRecommendation
import com.example.core.NetworkUsageReport
import com.example.core.NotificationProfile
import com.example.core.OneTimePairingManager
import com.example.core.OneTimePairingTicket
import com.example.core.ReceiverApprovalRule
import com.example.core.StorageStatus
import com.example.core.TempCleanupRetention
import com.example.core.ThemePreferences
import com.example.core.TransferTelemetryAnalyzer
import com.example.data.ClipboardItem
import com.example.data.ClipboardKind
import com.example.data.DiagnosticLogEntry
import com.example.data.FileCategory
import com.example.data.InboxItem
import com.example.data.LocalGuestStore
import com.example.data.OnlineShareSession
import com.example.data.PairedDeviceGrant
import com.example.data.ScheduledTransfer
import com.example.data.ShareAnyRepository
import com.example.data.TransferDirection
import com.example.data.TransferMode
import com.example.data.TransferRecord
import com.example.data.TransferStatus
import com.example.data.WatchFolderRule
import com.example.transfer.apps.ApkExportResult
import com.example.transfer.apps.InstalledAppEntry
import com.example.transfer.offline.ArchiveManager
import com.example.transfer.offline.DiscoveredDevice
import com.example.transfer.offline.LocalHttpTransferServer
import com.example.transfer.offline.NsdDiscoveryManager
import com.example.transfer.offline.OfflineServerSnapshot
import com.example.transfer.offline.PeerTransferProgress
import com.example.transfer.offline.SharedFileItem
import com.example.transfer.offline.TempCleanupManager
import com.example.transfer.offline.TempCleanupSummary
import com.example.transfer.offline.TransferNotifier
import com.example.transfer.offline.WifiDirectHelper
import com.example.transfer.online.ActiveTransferJob
import com.example.transfer.online.OnlineTransferEngine
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

sealed interface StreamUiState<out T> {
    data object Loading : StreamUiState<Nothing>
    data class Success<T>(val data: T) : StreamUiState<T>
    data class Error(val message: String) : StreamUiState<Nothing>
}

data class TransferAnalyticsSummary(
    val sentBytes: Long = 0L,
    val receivedBytes: Long = 0L,
    val completedCount: Int = 0,
    val verifiedCount: Int = 0,
)

class ShareAnyViewModel @JvmOverloads constructor(
    application: Application,
) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val isSignedIn: Boolean get() = Firebase.auth.currentUser != null
    private val repository by lazy { ShareAnyRepository(appContext) }
    private val guestStore = LocalGuestStore(appContext)
    private val prefs = ThemePreferences(appContext)
    val offlineServer = LocalHttpTransferServer(appContext)
    private val nsdDiscovery = NsdDiscoveryManager(appContext)
    val wifiDirect = WifiDirectHelper(appContext)
    val onlineEngine = OnlineTransferEngine(appContext)
    private val notifier = TransferNotifier(appContext)
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    val isGuestMode: Boolean get() = !isSignedIn
    val scheduledTransfers: StateFlow<List<ScheduledTransfer>> = guestStore.scheduled
    val diagnosticLogs: StateFlow<List<DiagnosticLogEntry>> = guestStore.logs
    val inboxItems: StateFlow<List<InboxItem>> = guestStore.inboxItems
    val pairedDevices: StateFlow<List<PairedDeviceGrant>> = guestStore.pairedDevices
    val watchFolders: StateFlow<List<WatchFolderRule>> = guestStore.watchFolders
    val favoriteDevices = guestStore.favoriteDevices
    val notifications = guestStore.notifications

    private val pairingManager = OneTimePairingManager()
    private val _pairingTicket = MutableStateFlow<OneTimePairingTicket?>(null)
    val pairingTicket: StateFlow<OneTimePairingTicket?> = _pairingTicket.asStateFlow()

    // Pending approval modal when a remote device submits a valid one-time pairing code
    private val _pendingPairingRequest = MutableStateFlow<Pair<String, String>?>(null)
    val pendingPairingRequest: StateFlow<Pair<String, String>?> = _pendingPairingRequest.asStateFlow()

    private val _tempCleanupSummary = MutableStateFlow(TempCleanupSummary())
    val tempCleanupSummary: StateFlow<TempCleanupSummary> = _tempCleanupSummary.asStateFlow()

    private val _archiveStatus = MutableStateFlow<String?>(null)
    val archiveStatus: StateFlow<String?> = _archiveStatus.asStateFlow()

    private val _lastSafeReport = MutableStateFlow("")
    val lastSafeReport: StateFlow<String> = _lastSafeReport.asStateFlow()

    val settings: StateFlow<LocalSettings> = prefs.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = LocalSettings(),
    )

    val serverState: StateFlow<OfflineServerSnapshot> = offlineServer.state
    val nsdDevices: StateFlow<List<DiscoveredDevice>> = nsdDiscovery.devices
    val nsdStatus: StateFlow<String> = nsdDiscovery.status
    val wifiDirectPeers: StateFlow<List<DiscoveredDevice>> = wifiDirect.peers
    val wifiDirectStatus: StateFlow<String> = wifiDirect.status
    val onlineJob: StateFlow<ActiveTransferJob?> = onlineEngine.job

    private val _selectedFiles = MutableStateFlow<List<SharedFileItem>>(emptyList())
    val selectedFiles: StateFlow<List<SharedFileItem>> = _selectedFiles.asStateFlow()

    private val _pairingPin = MutableStateFlow(FormatUtils.generateShortCode(6))
    val pairingPin: StateFlow<String> = _pairingPin.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _pendingScanUrl = MutableStateFlow("")
    val pendingScanUrl: StateFlow<String> = _pendingScanUrl.asStateFlow()

    private val _localAddresses = MutableStateFlow(FormatUtils.getLocalIpv4Addresses())
    val localAddresses: StateFlow<List<FormatUtils.LocalNetworkAddress>> = _localAddresses.asStateFlow()

    private val _networkRecommendation = MutableStateFlow(NetworkDiagnostics.analyze(appContext, false))
    val networkRecommendation: StateFlow<NetworkRecommendation> = _networkRecommendation.asStateFlow()

    private val _storageStatus = MutableStateFlow(NetworkDiagnostics.checkStorage(appContext))
    val storageStatus: StateFlow<StorageStatus> = _storageStatus.asStateFlow()

    private val _diagnosticsReport = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val diagnosticsReport: StateFlow<List<Pair<String, String>>> = _diagnosticsReport.asStateFlow()

    // Realtime Streams: Firestore when signed in, pure LocalGuestStore when in Guest Mode (zero backend account required)
    val transfersState: StateFlow<StreamUiState<List<TransferRecord>>> =
        if (Firebase.auth.currentUser != null) {
            repository.observeTransfers()
                .map<List<TransferRecord>, StreamUiState<List<TransferRecord>>> { StreamUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(StreamUiState.Error((fsError ?: error).message ?: "Failed to load transfer history."))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Loading)
        } else {
            guestStore.transfers
                .map<List<TransferRecord>, StreamUiState<List<TransferRecord>>> { StreamUiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Success(emptyList()))
        }

    val clipsState: StateFlow<StreamUiState<List<ClipboardItem>>> =
        if (Firebase.auth.currentUser != null) {
            repository.observeClips()
                .map<List<ClipboardItem>, StreamUiState<List<ClipboardItem>>> { StreamUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(StreamUiState.Error((fsError ?: error).message ?: "Failed to load shared clipboard."))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Loading)
        } else {
            guestStore.clips
                .map<List<ClipboardItem>, StreamUiState<List<ClipboardItem>>> { StreamUiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Success(emptyList()))
        }

    val sharesState: StateFlow<StreamUiState<List<OnlineShareSession>>> =
        if (Firebase.auth.currentUser != null) {
            repository.observeShares()
                .map<List<OnlineShareSession>, StreamUiState<List<OnlineShareSession>>> { StreamUiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(StreamUiState.Error((fsError ?: error).message ?: "Failed to load share sessions."))
                }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Loading)
        } else {
            guestStore.shares
                .map<List<OnlineShareSession>, StreamUiState<List<OnlineShareSession>>> { StreamUiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StreamUiState.Success(emptyList()))
        }

    val analyticsSummary: StateFlow<TransferAnalyticsSummary> = transfersState
        .map { state ->
            val items = (state as? StreamUiState.Success)?.data.orEmpty()
            TransferAnalyticsSummary(
                sentBytes = items.filter { it.parsedDirection == TransferDirection.SENT }.sumOf { it.fileSize },
                receivedBytes = items.filter { it.parsedDirection == TransferDirection.RECEIVED }.sumOf { it.fileSize },
                completedCount = items.count { it.parsedStatus == TransferStatus.COMPLETED },
                verifiedCount = items.count { it.sha256.isNotBlank() },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), TransferAnalyticsSummary())

    val usageReport: StateFlow<NetworkUsageReport> = transfersState
        .map { state ->
            val items = (state as? StreamUiState.Success)?.data.orEmpty()
            TransferTelemetryAnalyzer.buildUsageAndSpeedReport(items)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            TransferTelemetryAnalyzer.buildUsageAndSpeedReport(emptyList()),
        )

    init {
        offlineServer.setCallbacks(
            onDownloadDone = { tx ->
                notifier.notifyCompleted("File sent via Wi-Fi", tx.fileName, tx.bytesTransferred)
                guestStore.appendLog("INFO", "Sent ${tx.fileName} to ${tx.peerLabel} (${FormatUtils.formatBytes(tx.bytesTransferred)})")
                viewModelScope.launch {
                    recordTransferUnified(
                        TransferRecord(
                            fileName = tx.fileName,
                            fileSize = tx.totalBytes.coerceAtLeast(tx.bytesTransferred),
                            mimeType = "application/octet-stream",
                            category = FormatUtils.detectCategory(tx.fileName, null).name,
                            mode = TransferMode.OFFLINE_HTTP.name,
                            direction = TransferDirection.SENT.name,
                            status = TransferStatus.COMPLETED.name,
                            sha256 = tx.sha256,
                            peerDeviceName = tx.peerLabel,
                            downloadCount = 1L,
                            durationMillis = tx.durationMillis,
                            avgSpeedBytesPerSec = tx.speedBytesPerSec,
                            peakSpeedBytesPerSec = tx.peakSpeedBytesPerSec,
                            transportLabel = "Local Wi-Fi",
                        ),
                    )
                }
            },
            onUploadDone = { tx ->
                notifier.notifyCompleted("File received via Wi-Fi", tx.fileName, tx.bytesTransferred)
                guestStore.appendLog("INFO", "Received ${tx.fileName} from ${tx.peerLabel} (${FormatUtils.formatBytes(tx.bytesTransferred)})")
                viewModelScope.launch {
                    recordTransferUnified(
                        TransferRecord(
                            fileName = tx.fileName,
                            fileSize = tx.bytesTransferred,
                            mimeType = "application/octet-stream",
                            category = FormatUtils.detectCategory(tx.fileName, null).name,
                            mode = TransferMode.OFFLINE_HTTP.name,
                            direction = TransferDirection.RECEIVED.name,
                            status = TransferStatus.COMPLETED.name,
                            sha256 = tx.sha256,
                            peerDeviceName = tx.peerLabel,
                            localPath = tx.localPath,
                            durationMillis = tx.durationMillis,
                            avgSpeedBytesPerSec = tx.speedBytesPerSec,
                            peakSpeedBytesPerSec = tx.peakSpeedBytesPerSec,
                            transportLabel = "Local Wi-Fi",
                        ),
                    )
                }
            },
        )
        offlineServer.setExtendedCallbacks(
            onInboxPending = { item ->
                viewModelScope.launch {
                    guestStore.addInboxItem(item)
                    guestStore.appendLog("INFO", "Quarantined ${item.fileName} from ${item.senderLabel} (${item.sourceRoute}) awaiting approval.")
                    notifier.notifyInboxPending(item.senderLabel, item.fileName)
                    _statusBanner.value = "Incoming file waiting in Shared Inbox: ${item.fileName}"
                }
            },
            onClipboardReceived = { text, peerLabel ->
                guestStore.appendLog("INFO", "Received clipboard text from $peerLabel (${text.length} chars).")
                saveClipboardItem("From $peerLabel", text)
            },
            onPairingRequested = { code, remoteName ->
                val ok = pairingManager.consume(code)
                if (ok) {
                    val rawToken = FormatUtils.generateSecureToken(24)
                    _pairingTicket.value = null
                    _pendingPairingRequest.value = remoteName to rawToken
                    guestStore.appendLog("INFO", "One-time pairing request from $remoteName awaiting explicit approval.")
                    notifier.notifyPairingRequest(remoteName)
                } else {
                    guestStore.appendLog("WARN", "Rejected invalid/expired pairing attempt from $remoteName.")
                }
                ok
            },
            onRemoteAuthorized = { tokenHash ->
                val matched = guestStore.pairedDevices.value.firstOrNull {
                    it.remoteControlGranted && it.tokenHash == tokenHash
                }
                if (matched != null) {
                    viewModelScope.launch { guestStore.touchPairedDevice(matched.id) }
                }
                matched?.deviceName
            },
            onRemoteCommand = { deviceName, action, targetId ->
                val res = when (action) {
                    "stop" -> {
                        stopOfflineSession()
                        "Server stopped"
                    }
                    "cancel" -> {
                        if (targetId.isNotBlank()) {
                            cancelOfflineTransfer(targetId)
                            "Cancelled $targetId"
                        } else {
                            cancelOnlineJob()
                            "Cancelled active online job"
                        }
                    }
                    "list" -> "Active transfers: ${offlineServer.state.value.activeTransfers.size}"
                    else -> "Unknown command"
                }
                guestStore.appendLog("INFO", "Remote control [$action] executed by $deviceName: $res")
                res
            },
        )
        viewModelScope.launch {
            prefs.ensureGuestIdentity()
            guestStore.appendLog(
                "INFO",
                if (isSignedIn) "Started signed-in session (cloud sync enabled)." else "Started Guest Mode (no account required).",
            )
            refreshTempCleanup()
        }
        viewModelScope.launch {
            settings.collect { s ->
                notifier.profile = s.notificationProfile
                offlineServer.updateTransferPolicy(
                    maxConcurrent = s.maxConcurrentTransfers,
                    bandwidthLimitKbps = s.bandwidthLimitKbps,
                    autoOrganize = s.autoOrganizeReceived,
                )
                offlineServer.updateSecurityAndDropzonePolicy(
                    approvalRule = s.receiverApprovalRule,
                    lanClipboardSync = s.lanClipboardSyncEnabled,
                    dropzoneEnabled = s.dropzoneEnabled,
                    dropzoneMaxSizeMb = s.dropzoneMaxSizeMb,
                    dropzoneAllowedCategories = s.dropzoneAllowedCategories,
                    trustedNames = s.trustedDevices + guestStore.pairedDevices.value.map { it.deviceName },
                )
                _networkRecommendation.value = NetworkDiagnostics.analyze(appContext, s.dataSaverEnabled)
                if (s.tempCleanupRetention.maxAgeMillis != null) {
                    val (cnt, freed) = TempCleanupManager.runScheduledIfConfigured(appContext, s.tempCleanupRetention)
                    if (cnt > 0) {
                        guestStore.appendLog("INFO", "Auto-cleaned $cnt temp file(s) (${FormatUtils.formatBytes(freed)}).")
                        refreshTempCleanup()
                    }
                }
            }
        }
        registerNetworkWatcher()
        startSchedulerLoop()
        syncUserProfile()
    }

    private suspend fun recordTransferUnified(record: TransferRecord) {
        if (isSignedIn) {
            repository.recordTransfer(record)
        } else {
            guestStore.addTransfer(record)
        }
    }

    private suspend fun recordShareUnified(session: OnlineShareSession) {
        if (isSignedIn) {
            repository.recordShareSession(session)
        } else {
            guestStore.addShareSession(session)
        }
    }

    private fun registerNetworkWatcher() {
        val cm = connectivityManager ?: return
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                refreshNetworkInfo()
                guestStore.appendLog("INFO", "Network available — refreshed LAN addresses & recommendations.")
            }

            override fun onLost(network: Network) {
                refreshNetworkInfo()
                guestStore.appendLog("WARN", "Network changed or disconnected — check active transfer recovery.")
            }
        }
        networkCallback = cb
        runCatching { cm.registerDefaultNetworkCallback(cb) }
    }

    private fun startSchedulerLoop() {
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val now = System.currentTimeMillis()
                val due = guestStore.scheduled.value.filter { it.status == "Scheduled" && it.scheduledAtMillis <= now }
                due.forEach { sc ->
                    guestStore.updateScheduledStatus(sc.id, "Started")
                    val uris = sc.fileUris.mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
                    if (uris.isNotEmpty()) {
                        addFiles(uris)
                        if (sc.mode == "OFFLINE") {
                            startOfflineSession(sc.expiryMinutes, sc.downloadLimit, sc.passcode, settings.value.guestReceiveMode, sc.note)
                        } else {
                            uploadFirstFileOnline(sc.expiryMinutes, sc.downloadLimit, sc.passcode, sc.note)
                        }
                        _statusBanner.value = "Scheduled transfer started: ${sc.title}"
                        guestStore.appendLog("INFO", "Triggered scheduled transfer: ${sc.title}")
                    }
                }
                // In-app Folder Watch check (only runs while app is active; respects OS background limits)
                guestStore.watchFolders.value.filter { it.autoTransfer }.forEach { wf ->
                    scanWatchFolder(wf.id, silent = true)
                }
            }
        }
    }

    fun syncUserProfile() {
        val user = Firebase.auth.currentUser ?: return
        val s = settings.value
        viewModelScope.launch {
            repository.upsertUserProfile(
                displayName = user.displayName ?: user.email?.substringBefore('@') ?: "SHARE ANY User",
                deviceName = s.deviceName,
                themeMode = s.themeMode,
                onlineEndpointUrl = s.onlineEndpointUrl,
                defaultExpiryMinutes = s.defaultExpiryMinutes,
                defaultDownloadLimit = s.defaultDownloadLimit,
            )
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun refreshNetworkInfo() {
        _localAddresses.value = FormatUtils.getLocalIpv4Addresses()
        _networkRecommendation.value = NetworkDiagnostics.analyze(appContext, settings.value.dataSaverEnabled)
        _storageStatus.value = NetworkDiagnostics.checkStorage(appContext)
        offlineServer.refreshAddresses()
    }

    fun setPendingScanUrl(url: String) {
        _pendingScanUrl.value = url.trim()
    }

    fun rotatePairingPin() {
        _pairingPin.value = FormatUtils.generateShortCode(6)
    }

    fun rotateGuestSession() {
        viewModelScope.launch {
            val next = prefs.rotateGuestSessionId()
            guestStore.appendLog("INFO", "Rotated local session ID to $next")
            _statusBanner.value = "Generated new guest session ID."
        }
    }

    fun duplicateExistsForFileName(fileName: String): Boolean {
        val clean = FormatUtils.sanitizeFileName(fileName)
        val base = LocalHttpTransferServer.getDownloadsDirectory(appContext)
        if (File(base, clean).exists()) return true
        return FileCategory.entries.any { cat -> File(File(base, cat.label), clean).exists() }
    }

    fun clearGuestHistory() {
        viewModelScope.launch {
            guestStore.clearAllGuestHistory()
            _statusBanner.value = "Local guest history cleared."
        }
    }

    fun clearDiagnosticLogs() {
        guestStore.clearLogs()
    }

    fun runConnectionTest() {
        viewModelScope.launch {
            refreshNetworkInfo()
            val rec = _networkRecommendation.value
            val storage = _storageStatus.value
            val ips = _localAddresses.value
            val results = mutableListOf(
                "Connection" to "${rec.connectionType} (${if (rec.internetAvailable) "Internet" else "Offline"})",
                "Recommended" to rec.recommendedMode,
                "LAN IPv4" to (ips.firstOrNull()?.ip ?: "None — join Wi-Fi or start Hotspot"),
                "Free Storage" to FormatUtils.formatBytes(storage.freeBytes),
            )
            if (offlineServer.state.value.running) {
                val port = offlineServer.state.value.port
                val localProbe = onlineEngine.probeEndpoint("http://127.0.0.1:$port/ping")
                results.add("Local Server" to localProbe.getOrElse { "Unreachable: ${it.message}" })
            } else {
                results.add("Local Server" to "Standby (start Send or Receive to test)")
            }
            val ep = settings.value.onlineEndpointUrl
            if (ep.isNotBlank()) {
                val remoteProbe = onlineEngine.probeEndpoint(ep)
                results.add("Online Relay" to remoteProbe.getOrElse { "Failed: ${it.message}" })
            } else {
                results.add("Online Relay" to "Not configured (optional)")
            }
            _diagnosticsReport.value = results
            guestStore.appendLog("INFO", "Ran connection test: ${rec.connectionType}, ${ips.size} LAN interface(s).")
        }
    }

    fun scheduleCurrentQueue(delayMinutes: Int, mode: String, expiryMinutes: Int, downloadLimit: Int, passcode: String, note: String) {
        val files = _selectedFiles.value
        if (files.isEmpty()) {
            _statusBanner.value = "Queue at least one file before scheduling."
            return
        }
        val targetMs = System.currentTimeMillis() + delayMinutes * 60_000L
        val summary = if (files.size == 1) files.first().name else "${files.first().name} + ${files.size - 1} more"
        val item = ScheduledTransfer(
            id = "sc_${FormatUtils.generateShortCode(8)}",
            title = summary,
            fileCount = files.size,
            fileUris = files.map { it.uri.toString() },
            mode = mode,
            note = note.trim().take(300),
            scheduledAtMillis = targetMs,
            expiryMinutes = expiryMinutes,
            downloadLimit = downloadLimit,
            passcode = passcode,
        )
        viewModelScope.launch {
            guestStore.addScheduled(item)
            guestStore.appendLog("INFO", "Scheduled $summary in ${delayMinutes}m ($mode).")
            _statusBanner.value = "Scheduled for ${FormatUtils.formatTimestamp(targetMs)} (keep app open for trigger)."
        }
    }

    fun cancelScheduledTransfer(id: String) {
        viewModelScope.launch {
            guestStore.updateScheduledStatus(id, "Cancelled")
            _statusBanner.value = "Scheduled transfer cancelled."
        }
    }

    // --- File & Folder Selection ---
    fun addFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    val (name, size) = FormatUtils.queryDisplayNameAndSize(appContext.contentResolver, uri)
                    val mime = appContext.contentResolver.getType(uri) ?: "application/octet-stream"
                    val category = FormatUtils.detectCategory(name, mime)
                    SharedFileItem(
                        id = FormatUtils.generateShortCode(8),
                        uri = uri,
                        name = name,
                        size = size,
                        mimeType = mime,
                        category = category,
                        hashing = true,
                    )
                }
            }
            val existingSnapshot = _selectedFiles.value
            val existingUris = existingSnapshot.map { it.uri }.toSet()
            val existingNameSize = existingSnapshot.map { it.name.lowercase() to it.size }.toSet()
            var duplicateCount = 0
            val uniqueNew = added.filter { item ->
                if (item.uri in existingUris) return@filter false
                if (item.size > 0L && (item.name.lowercase() to item.size) in existingNameSize) {
                    duplicateCount++
                }
                true
            }
            if (uniqueNew.isNotEmpty()) {
                _selectedFiles.update { current -> current + uniqueNew }
                offlineServer.updateSharedFiles(_selectedFiles.value)
            }
            if (duplicateCount > 0) {
                _statusBanner.value = "Detected $duplicateCount possible duplicate file(s) matching name and size."
            }

            // Compute SHA-256 checksums asynchronously using 64KB streaming buffer
            uniqueNew.forEach { item ->
                viewModelScope.launch(Dispatchers.IO) {
                    val hash = LocalHttpTransferServer.computeItemSha256(appContext, item.uri)
                    var hashDup = false
                    _selectedFiles.update { list ->
                        if (hash.isNotBlank() && list.any { it.id != item.id && it.sha256 == hash }) {
                            hashDup = true
                        }
                        list.map { if (it.id == item.id) it.copy(sha256 = hash, hashing = false) else it }
                    }
                    if (hashDup) {
                        _statusBanner.value = "Duplicate detected (identical SHA-256): ${item.name}"
                    }
                    offlineServer.updateSharedFiles(_selectedFiles.value)
                }
            }
        }
    }

    fun queueExportedApp(result: ApkExportResult, app: InstalledAppEntry) {
        val mime = when (result.format.extension) {
            "apk" -> "application/vnd.android.package-archive"
            else -> "application/zip"
        }
        val item = SharedFileItem(
            id = FormatUtils.generateShortCode(8),
            uri = result.uri,
            name = result.file.name,
            size = result.sizeBytes,
            mimeType = mime,
            category = FileCategory.APK,
            sha256 = result.sha256,
            hashing = false,
        )
        _selectedFiles.update { current ->
            if (current.any { it.sha256 == item.sha256 && item.sha256.isNotBlank() }) current else current + item
        }
        offlineServer.updateSharedFiles(_selectedFiles.value)
        _statusBanner.value = "Queued ${app.appName} (${result.format.label}, ${result.includedParts} part${if (result.includedParts == 1) "" else "s"})."
    }

    fun addFolderTree(treeUri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return@launch
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val collected = mutableListOf<Uri>()
            runCatching {
                appContext.contentResolver.query(
                    childrenUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext() && collected.size < 100) {
                        val id = cursor.getString(0) ?: continue
                        val mime = cursor.getString(1).orEmpty()
                        if (mime != DocumentsContract.Document.MIME_TYPE_DIR) {
                            collected.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, id))
                        }
                    }
                }
            }
            if (collected.isNotEmpty()) {
                addFiles(collected)
                _statusBanner.value = "Queued ${collected.size} file(s) from folder."
            } else {
                _statusBanner.value = "No top-level files found in selected folder."
            }
        }
    }

    fun removeFile(id: String) {
        _selectedFiles.update { it.filterNot { f -> f.id == id } }
        offlineServer.updateSharedFiles(_selectedFiles.value)
    }

    fun clearFiles() {
        _selectedFiles.value = emptyList()
        offlineServer.updateSharedFiles(emptyList())
    }

    // --- Offline Transfer Server ---
    fun startOfflineSession(
        expiryMinutes: Int,
        downloadLimit: Int,
        passcode: String,
        allowBrowserUpload: Boolean = true,
        note: String = "",
    ) {
        refreshNetworkInfo()
        offlineServer.updateSharedFiles(_selectedFiles.value)
        val snap = offlineServer.start(
            senderDeviceName = settings.value.deviceName,
            expiryMinutes = expiryMinutes,
            maxDownloads = downloadLimit,
            passcode = passcode,
            enableUpload = allowBrowserUpload,
            note = note,
            receiveCode = _pairingPin.value,
        )
        if (snap.running) {
            nsdDiscovery.registerService(settings.value.deviceName, snap.port)
            val files = _selectedFiles.value
            val summary = when {
                files.isEmpty() -> "Receive / Upload Session"
                files.size == 1 -> files.first().name
                else -> "${files.first().name} + ${files.size - 1} more"
            }
            guestStore.appendLog("INFO", "Offline server started on port ${snap.port} (code ${snap.quickCode}).")
            viewModelScope.launch {
                recordShareUnified(
                    OnlineShareSession(
                        shareCode = snap.quickCode.ifBlank { FormatUtils.generateShortCode(6) },
                        summaryName = summary,
                        totalSize = files.sumOf { it.size },
                        itemCount = files.size.coerceAtLeast(1).toLong(),
                        expiresAtMillis = snap.expiresAtMillis,
                        downloadLimit = downloadLimit.toLong(),
                        downloadCount = 0L,
                        passwordProtected = passcode.isNotBlank(),
                        passwordHash = if (passcode.isNotBlank()) FormatUtils.sha256String(passcode) else "",
                        shareUrl = snap.primaryUrl,
                        sha256Summary = files.firstOrNull()?.sha256.orEmpty(),
                        storageMode = "LOCAL_LAN",
                        note = note.trim().take(400),
                        active = true,
                    ),
                )
            }
            _statusBanner.value = "Local Wi-Fi server active on port ${snap.port} (no internet required)."
        } else if (snap.error.isNotBlank()) {
            guestStore.appendLog("ERROR", snap.error)
            _statusBanner.value = snap.error
        }
    }

    fun stopOfflineSession() {
        nsdDiscovery.unregisterService()
        offlineServer.stop()
        _statusBanner.value = "Local transfer server stopped."
    }

    fun cancelOfflineTransfer(transferId: String) {
        offlineServer.cancelTransfer(transferId)
    }

    // --- Discovery ---
    fun startNearbyDiscovery() {
        refreshNetworkInfo()
        nsdDiscovery.startDiscovery()
    }

    fun stopNearbyDiscovery() {
        nsdDiscovery.stopDiscovery()
    }

    fun startWifiDirectScan() {
        wifiDirect.discoverPeers()
    }

    // --- Online Transfer Engine ---
    fun uploadFirstFileOnline(expiryMinutes: Int, downloadLimit: Int, passcode: String, note: String = "") {
        val item = _selectedFiles.value.firstOrNull() ?: run {
            _statusBanner.value = "Select a file first."
            return
        }
        val endpoint = settings.value.onlineEndpointUrl
        if (endpoint.isBlank()) {
            _statusBanner.value = "Configure your HTTPS Web Receiver endpoint in Settings to upload over the internet, or use Local Wi-Fi (zero setup)."
            return
        }
        viewModelScope.launch {
            val result = onlineEngine.uploadToEndpoint(endpoint, item, expiryMinutes, downloadLimit, passcode, note)
            result.onSuccess { url ->
                notifier.notifyCompleted("Online link ready", item.name, item.size)
                guestStore.appendLog("INFO", "Uploaded ${item.name} to HTTPS relay.")
                recordShareUnified(
                    OnlineShareSession(
                        shareCode = FormatUtils.generateShortCode(8),
                        summaryName = item.name,
                        totalSize = item.size,
                        itemCount = 1L,
                        expiresAtMillis = System.currentTimeMillis() + expiryMinutes * 60_000L,
                        downloadLimit = downloadLimit.toLong(),
                        passwordProtected = passcode.isNotBlank(),
                        passwordHash = if (passcode.isNotBlank()) FormatUtils.sha256String(passcode) else "",
                        shareUrl = url,
                        sha256Summary = item.sha256,
                        storageMode = "EXTERNAL_HTTPS",
                        note = note.trim().take(400),
                        active = true,
                    ),
                )
                recordTransferUnified(
                    TransferRecord(
                        fileName = item.name,
                        fileSize = item.size,
                        mimeType = item.mimeType,
                        category = item.category.name,
                        mode = TransferMode.ONLINE_LINK.name,
                        direction = TransferDirection.SENT.name,
                        status = TransferStatus.COMPLETED.name,
                        sha256 = item.sha256,
                        shareUrl = url,
                        expiresAtMillis = System.currentTimeMillis() + expiryMinutes * 60_000L,
                        downloadLimit = downloadLimit.toLong(),
                        passwordProtected = passcode.isNotBlank(),
                    ),
                )
                _statusBanner.value = "Uploaded securely. Shareable link ready."
            }.onFailure { err ->
                guestStore.appendLog("ERROR", "Online upload failed: ${err.message}")
                _statusBanner.value = err.message ?: "Online upload failed."
            }
        }
    }

    fun downloadFromUrl(url: String, resume: Boolean = false) {
        val clean = url.trim()
        if (clean.isBlank()) {
            _statusBanner.value = "Enter or scan a valid transfer URL."
            return
        }
        viewModelScope.launch {
            val result = onlineEngine.downloadFile(
                url = clean,
                resumePartFile = resume,
                autoOrganize = settings.value.autoOrganizeReceived,
            )
            result.onSuccess { file ->
                val mode = if (FormatUtils.isLocalNetworkHost(clean)) TransferMode.OFFLINE_HTTP else TransferMode.ONLINE_LINK
                val sha = onlineEngine.job.value?.sha256.orEmpty()
                notifier.notifyCompleted("File downloaded", file.name, file.length())
                guestStore.appendLog("INFO", "Downloaded ${file.name} (${FormatUtils.formatBytes(file.length())}, SHA-256 verified).")
                recordTransferUnified(
                    TransferRecord(
                        fileName = file.name,
                        fileSize = file.length(),
                        mimeType = "application/octet-stream",
                        category = FormatUtils.detectCategory(file.name, null).name,
                        mode = mode.name,
                        direction = TransferDirection.RECEIVED.name,
                        status = TransferStatus.COMPLETED.name,
                        sha256 = sha,
                        shareUrl = clean,
                        localPath = file.absolutePath,
                    ),
                )
                _statusBanner.value = "Saved safely to ShareAny/${file.parentFile?.name}/${file.name}"
            }.onFailure { err ->
                guestStore.appendLog("WARN", "Download interrupted/failed: ${err.message}")
                _statusBanner.value = err.message ?: "Download failed."
            }
        }
    }

    fun resumeLastDownload() {
        val url = onlineEngine.job.value?.sourceUrl.orEmpty()
        if (url.isNotBlank()) downloadFromUrl(url, resume = true)
    }

    fun cancelOnlineJob() {
        onlineEngine.cancelActive()
    }

    // --- Clipboard & History ---
    fun saveClipboardItem(title: String, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) {
            _statusBanner.value = "Clipboard text cannot be empty."
            return
        }
        val kind = when {
            clean.startsWith("http://", true) || clean.startsWith("https://", true) -> ClipboardKind.LINK
            clean.length <= 160 -> ClipboardKind.MESSAGE
            else -> ClipboardKind.TEXT
        }
        offlineServer.updateClipboard(clean)
        viewModelScope.launch {
            if (isSignedIn) {
                repository.addClip(title, clean, kind)
                    .onSuccess { _statusBanner.value = "Shared to clipboard & local browser receiver." }
                    .onFailure { _statusBanner.value = it.message ?: "Could not save clipboard item." }
            } else {
                guestStore.addClip(title, clean, kind)
                _statusBanner.value = "Saved locally & shared to local browser receiver."
            }
        }
    }

    fun toggleClipFavorite(item: ClipboardItem) {
        viewModelScope.launch {
            if (isSignedIn) repository.toggleClipFavorite(item.id, !item.favorite)
            else guestStore.toggleClipFavorite(item.id, !item.favorite)
        }
    }

    fun deleteClip(clipId: String) {
        viewModelScope.launch {
            if (isSignedIn) repository.deleteClip(clipId)
            else guestStore.deleteClip(clipId)
        }
    }

    fun toggleTransferFavorite(record: TransferRecord) {
        viewModelScope.launch {
            if (isSignedIn) repository.toggleTransferFavorite(record.id, !record.favorite)
            else guestStore.toggleTransferFavorite(record.id, !record.favorite)
        }
    }

    fun deleteTransfer(transferId: String) {
        viewModelScope.launch {
            if (isSignedIn) repository.deleteTransfer(transferId)
            else guestStore.deleteTransfer(transferId)
        }
    }

    fun revokeShareSession(shareId: String) {
        viewModelScope.launch {
            if (isSignedIn) {
                repository.deactivateShareSession(shareId)
                    .onSuccess { _statusBanner.value = "Share session deactivated." }
            } else {
                guestStore.deactivateShare(shareId)
                _statusBanner.value = "Local share session revoked."
            }
        }
    }

    // --- Settings & Theme ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefs.setThemeMode(mode)
            syncUserProfile()
        }
    }

    fun updateDeviceName(name: String) {
        viewModelScope.launch {
            prefs.setDeviceName(name)
            syncUserProfile()
            _statusBanner.value = "Device name updated."
        }
    }

    fun updateOnlineEndpoint(url: String) {
        viewModelScope.launch {
            prefs.setOnlineEndpointUrl(url)
            syncUserProfile()
            _statusBanner.value = if (url.isBlank()) "Endpoint cleared." else "Online endpoint saved."
        }
    }

    fun updateSecurityDefaults(expiryMinutes: Int, downloadLimit: Int, passwordDefault: Boolean) {
        viewModelScope.launch {
            prefs.setDefaultExpiryMinutes(expiryMinutes)
            prefs.setDefaultDownloadLimit(downloadLimit)
            prefs.setDefaultPasswordEnabled(passwordDefault)
            syncUserProfile()
        }
    }

    fun saveAdvancedPrefs(
        maxConcurrent: Int,
        bandwidthLimitKbps: Int,
        dataSaver: Boolean,
        guestMode: Boolean,
        autoOrganize: Boolean,
    ) {
        viewModelScope.launch {
            prefs.setAdvancedTransferPrefs(
                maxConcurrent = maxConcurrent,
                bandwidthLimitKbps = bandwidthLimitKbps,
                dataSaver = dataSaver,
                guestMode = guestMode,
                autoOrganize = autoOrganize,
            )
            _networkRecommendation.value = NetworkDiagnostics.analyze(appContext, dataSaver)
        }
    }

    fun addTrustedDevice(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            prefs.addTrustedDevice(clean)
            _statusBanner.value = "Added $clean to trusted devices."
        }
    }

    fun removeTrustedDevice(name: String) {
        viewModelScope.launch {
            prefs.removeTrustedDevice(name)
            _statusBanner.value = "Removed $name from trusted devices."
        }
    }

    // --- 15 Incremental Feature Actions ---
    fun setReceiverApprovalRule(rule: ReceiverApprovalRule) {
        viewModelScope.launch {
            prefs.setReceiverApprovalRule(rule)
            _statusBanner.value = "Approval rule: ${rule.label}"
        }
    }

    fun setNotificationProfile(profile: NotificationProfile) {
        viewModelScope.launch {
            prefs.setNotificationProfile(profile)
            notifier.profile = profile
            _statusBanner.value = "Notification profile: ${profile.label}"
        }
    }

    fun setTempCleanupRetention(retention: TempCleanupRetention) {
        viewModelScope.launch {
            prefs.setTempCleanupRetention(retention)
            _statusBanner.value = "Temp cleanup policy: ${retention.label}"
        }
    }

    fun setLanClipboardSync(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setLanClipboardSyncEnabled(enabled)
            _statusBanner.value = if (enabled) "Universal LAN clipboard enabled." else "Universal LAN clipboard paused."
        }
    }

    fun saveDropzonePolicy(enabled: Boolean, maxSizeMb: Int, allowedCategories: Set<String>) {
        viewModelScope.launch {
            prefs.setDropzonePolicy(enabled, maxSizeMb, allowedCategories)
            _statusBanner.value = if (enabled) "Public Upload Dropzone active (drop-only, ${maxSizeMb} MB max)." else "Public Upload Dropzone disabled."
        }
    }

    // Shared Inbox Approval / Rejection
    fun approveInboxItem(id: String) {
        val item = guestStore.inboxItems.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val src = File(item.quarantinePath)
            var finalPath = item.quarantinePath
            if (src.exists()) {
                val baseDir = LocalHttpTransferServer.getDownloadsDirectory(appContext)
                val targetDir = if (settings.value.autoOrganizeReceived) {
                    NetworkDiagnostics.organizedSubfolderFor(baseDir, FileCategory.entries.firstOrNull { it.name == item.category } ?: FileCategory.OTHER)
                } else baseDir
                val dest = LocalHttpTransferServer.uniqueTargetFile(targetDir, item.fileName)
                val moved = src.renameTo(dest) || runCatching { src.copyTo(dest, overwrite = false); src.delete() }.isSuccess
                if (moved) finalPath = dest.absolutePath
            }
            guestStore.updateInboxStatus(id, "Approved", finalPath)
            recordTransferUnified(
                TransferRecord(
                    fileName = item.fileName,
                    fileSize = item.fileSize,
                    mimeType = item.mimeType,
                    category = item.category,
                    mode = TransferMode.OFFLINE_HTTP.name,
                    direction = TransferDirection.RECEIVED.name,
                    status = TransferStatus.COMPLETED.name,
                    sha256 = item.sha256,
                    peerDeviceName = item.senderLabel,
                    localPath = finalPath,
                    transportLabel = if (item.sourceRoute == "DROPZONE") "Public Dropzone" else "Local Wi-Fi",
                ),
            )
            guestStore.appendLog("INFO", "Approved inbox file: ${item.fileName} from ${item.senderLabel}")
            _statusBanner.value = "Saved ${item.fileName} to Downloads/ShareAny."
        }
    }

    fun rejectInboxItem(id: String) {
        val item = guestStore.inboxItems.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(item.quarantinePath).delete() }
            guestStore.updateInboxStatus(id, "Rejected", "")
            guestStore.appendLog("INFO", "Rejected & removed quarantined file: ${item.fileName}")
            _statusBanner.value = "Rejected ${item.fileName}."
        }
    }

    // One-Time Secure Pairing & Remote Transfer Control
    fun generateOneTimePairingTicket() {
        val ticket = pairingManager.generate(ttlMinutes = 5)
        _pairingTicket.value = ticket
        guestStore.appendLog("INFO", "Generated single-use pairing ticket (expires in 5 minutes).")
        _statusBanner.value = "One-time pairing code ready (valid 5 min)."
    }

    fun revokeOneTimePairingTicket() {
        pairingManager.revoke()
        _pairingTicket.value = null
        _statusBanner.value = "Active pairing code revoked."
    }

    fun approvePendingPairing(grantRemoteControl: Boolean) {
        val req = _pendingPairingRequest.value ?: return
        _pendingPairingRequest.value = null
        val (deviceName, rawToken) = req
        viewModelScope.launch {
            val grant = PairedDeviceGrant(
                id = "pair_${FormatUtils.generateShortCode(8)}",
                deviceName = deviceName,
                tokenHash = FormatUtils.sha256String(rawToken),
                remoteControlGranted = grantRemoteControl,
                createdAtMillis = System.currentTimeMillis(),
            )
            guestStore.addPairedDevice(grant)
            prefs.addTrustedDevice(deviceName)
            guestStore.appendLog("INFO", "Paired $deviceName (remoteControl=$grantRemoteControl).")
            _statusBanner.value = "Paired $deviceName${if (grantRemoteControl) " with remote control" else ""}."
        }
    }

    fun declinePendingPairing() {
        val req = _pendingPairingRequest.value ?: return
        _pendingPairingRequest.value = null
        guestStore.appendLog("WARN", "Declined pairing request from ${req.first}.")
        _statusBanner.value = "Declined pairing request."
    }

    fun togglePairedRemoteControl(id: String, granted: Boolean) {
        viewModelScope.launch {
            guestStore.updatePairedRemotePermission(id, granted)
            guestStore.appendLog("INFO", "Updated remote transfer control permission ($granted) for grant $id.")
        }
    }

    fun revokePairedDevice(id: String) {
        viewModelScope.launch {
            guestStore.revokePairedDevice(id)
            guestStore.appendLog("INFO", "Revoked paired device grant $id.")
            _statusBanner.value = "Paired device revoked."
        }
    }

    fun revokeAllPairedDevices() {
        viewModelScope.launch {
            guestStore.revokeAllPairedDevices()
            pairingManager.revoke()
            _pairingTicket.value = null
            guestStore.appendLog("INFO", "Revoked all paired device grants.")
            _statusBanner.value = "All paired devices revoked."
        }
    }

    // Folder Watch (SAF persisted URI, honest in-app execution)
    fun addWatchFolder(treeUri: Uri) {
        runCatching {
            appContext.contentResolver.takePersistableUriPermission(
                treeUri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val label = treeUri.lastPathSegment?.substringAfter(':')?.substringAfterLast('/').orEmpty().ifBlank { "Watched Folder" }
        val rule = WatchFolderRule(
            id = "wf_${FormatUtils.generateShortCode(8)}",
            treeUri = treeUri.toString(),
            label = label,
            autoTransfer = false,
            lastScanMillis = 0L,
        )
        viewModelScope.launch {
            guestStore.upsertWatchFolder(rule)
            guestStore.appendLog("INFO", "Added watched folder: $label (manual review mode).")
            _statusBanner.value = "Watching folder: $label"
            scanWatchFolder(rule.id, silent = false)
        }
    }

    fun toggleWatchFolderAuto(id: String, enabled: Boolean) {
        val existing = guestStore.watchFolders.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            guestStore.upsertWatchFolder(existing.copy(autoTransfer = enabled))
            prefs.setFolderWatchAutoTransfer(enabled)
            _statusBanner.value = if (enabled) "Auto-queue enabled for ${existing.label} (runs while app is open)." else "Switched ${existing.label} to review mode."
        }
    }

    fun removeWatchFolder(id: String) {
        viewModelScope.launch {
            guestStore.removeWatchFolder(id)
            _statusBanner.value = "Removed watched folder."
        }
    }

    fun scanWatchFolder(id: String, silent: Boolean = false) {
        val rule = guestStore.watchFolders.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val treeUri = runCatching { Uri.parse(rule.treeUri) }.getOrNull() ?: return@launch
            val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return@launch
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val newUris = mutableListOf<Uri>()
            val newSigs = rule.seenSignatures.toMutableSet()
            runCatching {
                appContext.contentResolver.query(
                    childrenUri,
                    arrayOf(
                        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        DocumentsContract.Document.COLUMN_SIZE,
                        DocumentsContract.Document.COLUMN_MIME_TYPE,
                    ),
                    null,
                    null,
                    null,
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val cid = cursor.getString(0) ?: continue
                        val name = cursor.getString(1).orEmpty()
                        val size = cursor.getLong(2)
                        val mime = cursor.getString(3).orEmpty()
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                        val sig = "$name|$size"
                        if (newSigs.add(sig)) {
                            newUris.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, cid))
                        }
                    }
                }
            }
            guestStore.upsertWatchFolder(
                rule.copy(
                    lastScanMillis = System.currentTimeMillis(),
                    seenSignatures = newSigs,
                ),
            )
            if (newUris.isNotEmpty()) {
                addFiles(newUris)
                guestStore.appendLog("INFO", "Folder Watch (${rule.label}) queued ${newUris.size} new file(s).")
                if (rule.autoTransfer && !offlineServer.state.value.running) {
                    startOfflineSession(settings.value.defaultExpiryMinutes, settings.value.defaultDownloadLimit, "", settings.value.guestReceiveMode, "Auto-shared from ${rule.label}")
                }
                if (!silent) _statusBanner.value = "Queued ${newUris.size} new file(s) from ${rule.label}."
            } else if (!silent) {
                _statusBanner.value = "No new files found in ${rule.label}."
            }
        }
    }

    // Smart Archive Manager
    fun createArchiveFromQueue() {
        val items = _selectedFiles.value
        if (items.isEmpty()) {
            _statusBanner.value = "Queue files first to bundle into a ZIP archive."
            return
        }
        viewModelScope.launch {
            _archiveStatus.value = "Creating ZIP archive..."
            ArchiveManager.createZipArchive(appContext, items)
                .onSuccess { res ->
                    val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", res.file)
                    val archived = SharedFileItem(
                        id = FormatUtils.generateShortCode(8),
                        uri = uri,
                        name = res.file.name,
                        size = res.sizeBytes,
                        mimeType = "application/zip",
                        category = FileCategory.ARCHIVE,
                        sha256 = res.sha256,
                    )
                    _selectedFiles.update { it + archived }
                    offlineServer.updateSharedFiles(_selectedFiles.value)
                    _archiveStatus.value = "Created ${res.file.name} (${res.entryCount} files, ${FormatUtils.formatBytes(res.sizeBytes)})"
                    guestStore.appendLog("INFO", "Created archive ${res.file.name} (${res.entryCount} files).")
                    refreshTempCleanup()
                }
                .onFailure { err ->
                    _archiveStatus.value = "Archive failed: ${err.message}"
                }
        }
    }

    fun extractArchiveSafely(uri: Uri, label: String) {
        viewModelScope.launch {
            _archiveStatus.value = "Inspecting & extracting safely..."
            ArchiveManager.extractZipSafely(appContext, uri, label)
                .onSuccess { res ->
                    _archiveStatus.value = "Extracted ${res.extractedFiles} item(s) safely (${FormatUtils.formatBytes(res.totalBytes)}) to ShareAny/Archives/${res.outputDir.name}"
                    guestStore.appendLog("INFO", "Extracted ${res.extractedFiles} entries from $label safely.")
                }
                .onFailure { err ->
                    _archiveStatus.value = "Extraction blocked: ${err.message}"
                    guestStore.appendLog("WARN", "Blocked unsafe/invalid archive $label: ${err.message}")
                }
        }
    }

    // Automatic / Manual Temp File Cleanup
    fun refreshTempCleanup() {
        viewModelScope.launch {
            _tempCleanupSummary.value = TempCleanupManager.inspect(appContext)
        }
    }

    fun runTempCleanup(manualAll: Boolean = true) {
        viewModelScope.launch {
            val maxAge = if (manualAll) null else settings.value.tempCleanupRetention.maxAgeMillis
            val (count, freed) = TempCleanupManager.cleanup(appContext, maxAge)
            refreshTempCleanup()
            guestStore.appendLog("INFO", "Cleaned $count temp file(s), freed ${FormatUtils.formatBytes(freed)}.")
            _statusBanner.value = if (count > 0) "Cleaned $count temp file(s) (${FormatUtils.formatBytes(freed)} freed)." else "No temporary files to clean."
        }
    }

    // Privacy-Safe Diagnostic Report Export
    fun buildSanitizedDiagnosticReport(): String {
        val s = settings.value
        val rec = _networkRecommendation.value
        val report = DiagnosticRedactor.buildSafeReportText(
            appVersion = "1.0",
            deviceModel = Build.MODEL.orEmpty().ifBlank { "Android" },
            androidApi = Build.VERSION.SDK_INT,
            isGuestMode = isGuestMode,
            connectionSummary = "${rec.connectionType} (${if (rec.internetAvailable) "Internet" else "Offline LAN"})",
            recommendedMode = rec.recommendedMode,
            freeStorageLabel = FormatUtils.formatBytes(_storageStatus.value.freeBytes),
            approvalRuleLabel = s.receiverApprovalRule.label,
            notificationProfileLabel = s.notificationProfile.label,
            cleanupRetentionLabel = s.tempCleanupRetention.label,
            dropzoneEnabled = s.dropzoneEnabled,
            pairedCount = guestStore.pairedDevices.value.size,
            pendingInboxCount = guestStore.inboxItems.value.count { it.status == "Pending" },
            recentLogLines = guestStore.logs.value.map { "${it.level}: ${it.message}" },
        )
        _lastSafeReport.value = report
        return report
    }

    fun exportSanitizedReportFile(context: Context): Uri? = runCatching {
        val text = buildSanitizedDiagnosticReport()
        val dir = File(appContext.cacheDir, "diagnostics").apply { mkdirs() }
        val file = File(dir, "share_any_diag_redacted_${System.currentTimeMillis()}.txt")
        file.writeText(text, Charsets.UTF_8)
        refreshTempCleanup()
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrNull()

    fun toggleFavoriteDevice(id: String, name: String, platform: String) {
        viewModelScope.launch {
            guestStore.toggleFavoriteDevice(id, name, platform)
        }
    }

    fun removeFavoriteDevice(id: String) {
        viewModelScope.launch {
            guestStore.removeFavoriteDevice(id)
        }
    }

    fun markAllNotificationsRead() {
        guestStore.markAllNotificationsRead()
    }

    fun clearNotifications() {
        guestStore.clearNotifications()
    }

    fun toggleQuickTheme() {
        val current = settings.value.themeMode
        val next = if (current == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { runCatching { connectivityManager?.unregisterNetworkCallback(it) } }
        nsdDiscovery.stopDiscovery()
        nsdDiscovery.unregisterService()
        offlineServer.stop()
        onlineEngine.cancelActive()
    }
}
