package com.example.transfer.offline

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DiscoveredDevice(
    val serviceName: String,
    val displayName: String,
    val host: String,
    val port: Int,
    val source: String, // "Local Wi-Fi (mDNS)" | "Wi-Fi Direct"
    val status: String,
)

/**
 * Real Android mDNS / NSD smart device discovery for nearby SHARE ANY instances.
 */
class NsdDiscoveryManager(context: Context) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val serviceType = "_shareany._tcp."

    private val _devices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredDevice>> = _devices.asStateFlow()

    private val _status = MutableStateFlow("Idle")
    val status: StateFlow<String> = _status.asStateFlow()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredName: String? = null

    fun registerService(deviceName: String, port: Int) {
        unregisterService()
        val mgr = nsdManager ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "ShareAny-${deviceName.replace(Regex("[^a-zA-Z0-9_-]"), "").take(20)}"
            this.serviceType = this@NsdDiscoveryManager.serviceType
            this.port = port
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                registeredName = serviceInfo.serviceName
            }
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    fun unregisterService() {
        val mgr = nsdManager ?: return
        registrationListener?.let { runCatching { mgr.unregisterService(it) } }
        registrationListener = null
        registeredName = null
    }

    fun startDiscovery() {
        stopDiscovery()
        val mgr = nsdManager ?: run {
            _status.value = "Network discovery unavailable on this device"
            return
        }
        _status.value = "Scanning local Wi-Fi..."
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _status.value = "Listening for nearby SHARE ANY devices"
            }
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                if (serviceInfo.serviceName == registeredName) return
                @Suppress("DEPRECATION")
                runCatching {
                    mgr.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                @Suppress("DEPRECATION")
                                val hostAddr = info.host?.hostAddress ?: return
                                val dev = DiscoveredDevice(
                                    serviceName = info.serviceName,
                                    displayName = info.serviceName.removePrefix("ShareAny-").ifBlank { "Nearby Device" },
                                    host = hostAddr,
                                    port = info.port,
                                    source = "Local Wi-Fi (mDNS)",
                                    status = "Ready",
                                )
                                _devices.update { current ->
                                    (current.filterNot { it.serviceName == dev.serviceName } + dev)
                                }
                            }
                        },
                    )
                }
            }
            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                _devices.update { list -> list.filterNot { it.serviceName == serviceInfo.serviceName } }
            }
            override fun onDiscoveryStopped(serviceType: String) {
                _status.value = "Discovery stopped"
            }
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _status.value = "Local discovery failed (code $errorCode)"
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching { mgr.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { _status.value = "Unable to start discovery: ${it.message}" }
    }

    fun stopDiscovery() {
        val mgr = nsdManager ?: return
        discoveryListener?.let { runCatching { mgr.stopServiceDiscovery(it) } }
        discoveryListener = null
    }
}
