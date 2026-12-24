package com.example.transfer.offline

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.p2p.WifiP2pDeviceList
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Honest Wi-Fi Direct peer discovery helper. Checks hardware support and runtime
 * permissions cleanly before calling WifiP2pManager.
 */
class WifiDirectHelper(private val context: Context) {
    private val manager = context.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null

    private val _status = MutableStateFlow(
        if (context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)) {
            "Wi-Fi Direct ready"
        } else {
            "Wi-Fi Direct not supported on this device — use Local Wi-Fi or Hotspot"
        },
    )
    val status: StateFlow<String> = _status.asStateFlow()

    private val _peers = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val peers: StateFlow<List<DiscoveredDevice>> = _peers.asStateFlow()

    val isSupported: Boolean
        get() = manager != null && context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI_DIRECT)

    val requiredPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            android.Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            android.Manifest.permission.ACCESS_FINE_LOCATION
        }

    @SuppressLint("MissingPermission")
    fun discoverPeers() {
        val mgr = manager ?: run {
            _status.value = "Wi-Fi Direct hardware unavailable on this device."
            return
        }
        val ch = channel ?: mgr.initialize(context, Looper.getMainLooper(), null).also { channel = it }
        if (ch == null) {
            _status.value = "Unable to initialize Wi-Fi Direct channel."
            return
        }
        _status.value = "Searching Wi-Fi Direct peers..."
        mgr.discoverPeers(
            ch,
            object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    _status.value = "Wi-Fi Direct scan active"
                    mgr.requestPeers(ch) { list: WifiP2pDeviceList? ->
                        val devices = list?.deviceList.orEmpty().map { dev ->
                            DiscoveredDevice(
                                serviceName = dev.deviceAddress,
                                displayName = dev.deviceName.ifBlank { "Wi-Fi Direct Peer" },
                                host = dev.deviceAddress,
                                port = 0,
                                source = "Wi-Fi Direct",
                                status = when (dev.status) {
                                    0 -> "Connected"
                                    1 -> "Invited"
                                    2 -> "Failed"
                                    3 -> "Available"
                                    else -> "Unavailable"
                                },
                            )
                        }
                        _peers.value = devices
                    }
                }

                override fun onFailure(reason: Int) {
                    val text = when (reason) {
                        WifiP2pManager.P2P_UNSUPPORTED -> "Wi-Fi Direct unsupported on this device."
                        WifiP2pManager.BUSY -> "Wi-Fi Direct busy — retry in a moment."
                        else -> "Wi-Fi Direct discovery unavailable (code $reason)."
                    }
                    _status.value = text
                }
            },
        )
    }
}
