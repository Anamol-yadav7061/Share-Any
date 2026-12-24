package com.example.core

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.shareAnyDataStore: DataStore<Preferences> by preferencesDataStore(name = "share_any_prefs")

data class LocalSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val deviceName: String = defaultDeviceName(),
    val defaultExpiryMinutes: Int = 60,
    val defaultDownloadLimit: Int = 10,
    val defaultPasswordEnabled: Boolean = false,
    val onlineEndpointUrl: String = "",
    val maxConcurrentTransfers: Int = 3,
    val bandwidthLimitKbps: Int = 0, // 0 = unlimited
    val dataSaverEnabled: Boolean = false,
    val guestReceiveMode: Boolean = true,
    val autoOrganizeReceived: Boolean = true,
    val trustedDevices: Set<String> = emptySet(),
    val guestDeviceId: String = "",
    val guestSessionId: String = "",
    val receiverApprovalRule: ReceiverApprovalRule = ReceiverApprovalRule.TRUSTED_ONLY,
    val notificationProfile: NotificationProfile = NotificationProfile.STANDARD,
    val tempCleanupRetention: TempCleanupRetention = TempCleanupRetention.UNSET,
    val lanClipboardSyncEnabled: Boolean = true,
    val dropzoneEnabled: Boolean = false,
    val dropzoneMaxSizeMb: Int = 50,
    val dropzoneAllowedCategories: Set<String> = emptySet(),
    val folderWatchAutoTransfer: Boolean = false,
)

fun defaultDeviceName(): String {
    val model = Build.MODEL.orEmpty().trim()
    return model.ifBlank { "Android Device" }.take(40)
}

class ThemePreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val DEFAULT_EXPIRY_MINUTES = intPreferencesKey("default_expiry_minutes")
        val DEFAULT_DOWNLOAD_LIMIT = intPreferencesKey("default_download_limit")
        val DEFAULT_PASSWORD_ENABLED = booleanPreferencesKey("default_password_enabled")
        val ONLINE_ENDPOINT_URL = stringPreferencesKey("online_endpoint_url")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent_transfers")
        val BANDWIDTH_LIMIT_KBPS = intPreferencesKey("bandwidth_limit_kbps")
        val DATA_SAVER = booleanPreferencesKey("data_saver_enabled")
        val GUEST_RECEIVE = booleanPreferencesKey("guest_receive_mode")
        val AUTO_ORGANIZE = booleanPreferencesKey("auto_organize_received")
        val TRUSTED_DEVICES = stringSetPreferencesKey("trusted_devices")
        val GUEST_DEVICE_ID = stringPreferencesKey("guest_device_id")
        val GUEST_SESSION_ID = stringPreferencesKey("guest_session_id")
        val APPROVAL_RULE = stringPreferencesKey("receiver_approval_rule")
        val NOTIFICATION_PROFILE = stringPreferencesKey("notification_profile")
        val TEMP_CLEANUP_RETENTION = stringPreferencesKey("temp_cleanup_retention")
        val LAN_CLIPBOARD_SYNC = booleanPreferencesKey("lan_clipboard_sync_enabled")
        val DROPZONE_ENABLED = booleanPreferencesKey("dropzone_enabled")
        val DROPZONE_MAX_SIZE_MB = intPreferencesKey("dropzone_max_size_mb")
        val DROPZONE_ALLOWED_CATS = stringSetPreferencesKey("dropzone_allowed_categories")
        val FOLDER_WATCH_AUTO = booleanPreferencesKey("folder_watch_auto_transfer")
    }

    val settingsFlow: Flow<LocalSettings> = context.shareAnyDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val theme = ThemeMode.entries.firstOrNull { it.name == rawTheme } ?: ThemeMode.DARK
        LocalSettings(
            themeMode = theme,
            deviceName = prefs[Keys.DEVICE_NAME]?.takeIf { it.isNotBlank() } ?: defaultDeviceName(),
            defaultExpiryMinutes = (prefs[Keys.DEFAULT_EXPIRY_MINUTES] ?: 60).coerceIn(5, 10080),
            defaultDownloadLimit = (prefs[Keys.DEFAULT_DOWNLOAD_LIMIT] ?: 10).coerceIn(0, 1000),
            defaultPasswordEnabled = prefs[Keys.DEFAULT_PASSWORD_ENABLED] ?: false,
            onlineEndpointUrl = prefs[Keys.ONLINE_ENDPOINT_URL].orEmpty(),
            maxConcurrentTransfers = (prefs[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 6),
            bandwidthLimitKbps = (prefs[Keys.BANDWIDTH_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            guestReceiveMode = prefs[Keys.GUEST_RECEIVE] ?: true,
            autoOrganizeReceived = prefs[Keys.AUTO_ORGANIZE] ?: true,
            trustedDevices = prefs[Keys.TRUSTED_DEVICES] ?: emptySet(),
            guestDeviceId = prefs[Keys.GUEST_DEVICE_ID].orEmpty(),
            guestSessionId = prefs[Keys.GUEST_SESSION_ID].orEmpty(),
            receiverApprovalRule = ReceiverApprovalRule.entries.firstOrNull {
                it.name == prefs[Keys.APPROVAL_RULE]
            } ?: ReceiverApprovalRule.TRUSTED_ONLY,
            notificationProfile = NotificationProfile.entries.firstOrNull {
                it.name == prefs[Keys.NOTIFICATION_PROFILE]
            } ?: NotificationProfile.STANDARD,
            tempCleanupRetention = TempCleanupRetention.entries.firstOrNull {
                it.name == prefs[Keys.TEMP_CLEANUP_RETENTION]
            } ?: TempCleanupRetention.UNSET,
            lanClipboardSyncEnabled = prefs[Keys.LAN_CLIPBOARD_SYNC] ?: true,
            dropzoneEnabled = prefs[Keys.DROPZONE_ENABLED] ?: false,
            dropzoneMaxSizeMb = (prefs[Keys.DROPZONE_MAX_SIZE_MB] ?: 50).coerceIn(5, 500),
            dropzoneAllowedCategories = prefs[Keys.DROPZONE_ALLOWED_CATS] ?: emptySet(),
            folderWatchAutoTransfer = prefs[Keys.FOLDER_WATCH_AUTO] ?: false,
        )
    }

    suspend fun ensureGuestIdentity(): Pair<String, String> {
        var devId = ""
        var sessId = ""
        context.shareAnyDataStore.edit { prefs ->
            devId = prefs[Keys.GUEST_DEVICE_ID]?.takeIf { it.isNotBlank() }
                ?: "guest-${FormatUtils.generateShortCode(6).lowercase()}"
            sessId = prefs[Keys.GUEST_SESSION_ID]?.takeIf { it.isNotBlank() }
                ?: "sess-${FormatUtils.generateShortCode(8).lowercase()}"
            prefs[Keys.GUEST_DEVICE_ID] = devId
            prefs[Keys.GUEST_SESSION_ID] = sessId
        }
        return devId to sessId
    }

    suspend fun rotateGuestSessionId(): String {
        val next = "sess-${FormatUtils.generateShortCode(8).lowercase()}"
        context.shareAnyDataStore.edit { prefs ->
            prefs[Keys.GUEST_SESSION_ID] = next
        }
        return next
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.shareAnyDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDeviceName(name: String) {
        val clean = name.trim().take(80).ifBlank { defaultDeviceName() }
        context.shareAnyDataStore.edit { it[Keys.DEVICE_NAME] = clean }
    }

    suspend fun setDefaultExpiryMinutes(minutes: Int) {
        context.shareAnyDataStore.edit { it[Keys.DEFAULT_EXPIRY_MINUTES] = minutes.coerceIn(5, 10080) }
    }

    suspend fun setDefaultDownloadLimit(limit: Int) {
        context.shareAnyDataStore.edit { it[Keys.DEFAULT_DOWNLOAD_LIMIT] = limit.coerceIn(0, 1000) }
    }

    suspend fun setDefaultPasswordEnabled(enabled: Boolean) {
        context.shareAnyDataStore.edit { it[Keys.DEFAULT_PASSWORD_ENABLED] = enabled }
    }

    suspend fun setOnlineEndpointUrl(url: String) {
        context.shareAnyDataStore.edit { it[Keys.ONLINE_ENDPOINT_URL] = url.trim().take(300) }
    }

    suspend fun setAdvancedTransferPrefs(
        maxConcurrent: Int,
        bandwidthLimitKbps: Int,
        dataSaver: Boolean,
        guestMode: Boolean,
        autoOrganize: Boolean,
    ) {
        context.shareAnyDataStore.edit {
            it[Keys.MAX_CONCURRENT] = maxConcurrent.coerceIn(1, 6)
            it[Keys.BANDWIDTH_LIMIT_KBPS] = bandwidthLimitKbps.coerceAtLeast(0)
            it[Keys.DATA_SAVER] = dataSaver
            it[Keys.GUEST_RECEIVE] = guestMode
            it[Keys.AUTO_ORGANIZE] = autoOrganize
        }
    }

    suspend fun addTrustedDevice(name: String) {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return
        context.shareAnyDataStore.edit {
            it[Keys.TRUSTED_DEVICES] = (it[Keys.TRUSTED_DEVICES] ?: emptySet()) + clean
        }
    }

    suspend fun removeTrustedDevice(name: String) {
        context.shareAnyDataStore.edit {
            it[Keys.TRUSTED_DEVICES] = (it[Keys.TRUSTED_DEVICES] ?: emptySet()) - name
        }
    }

    suspend fun setReceiverApprovalRule(rule: ReceiverApprovalRule) {
        context.shareAnyDataStore.edit { it[Keys.APPROVAL_RULE] = rule.name }
    }

    suspend fun setNotificationProfile(profile: NotificationProfile) {
        context.shareAnyDataStore.edit { it[Keys.NOTIFICATION_PROFILE] = profile.name }
    }

    suspend fun setTempCleanupRetention(retention: TempCleanupRetention) {
        context.shareAnyDataStore.edit { it[Keys.TEMP_CLEANUP_RETENTION] = retention.name }
    }

    suspend fun setLanClipboardSyncEnabled(enabled: Boolean) {
        context.shareAnyDataStore.edit { it[Keys.LAN_CLIPBOARD_SYNC] = enabled }
    }

    suspend fun setDropzonePolicy(enabled: Boolean, maxSizeMb: Int, allowedCategories: Set<String>) {
        context.shareAnyDataStore.edit {
            it[Keys.DROPZONE_ENABLED] = enabled
            it[Keys.DROPZONE_MAX_SIZE_MB] = maxSizeMb.coerceIn(5, 500)
            it[Keys.DROPZONE_ALLOWED_CATS] = allowedCategories
        }
    }

    suspend fun setFolderWatchAutoTransfer(enabled: Boolean) {
        context.shareAnyDataStore.edit { it[Keys.FOLDER_WATCH_AUTO] = enabled }
    }
}
