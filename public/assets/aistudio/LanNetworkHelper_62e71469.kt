package com.example.data.lansync

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import java.net.Inet4Address
import java.net.NetworkInterface

/**
 * Local IPv4 interface helper and Android NSD (mDNS) discovery/advertisement
 * for `_relate-me-sync._tcp.` on local Wi-Fi and mobile hotspot networks.
 */
object LanNetworkHelper {
    const val SERVICE_TYPE = "_relate-me-sync._tcp."
    const val SERVICE_NAME_PREFIX = "RelateMe-"

    fun findLocalPrivateIpv4(): String {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            val candidates = mutableListOf<Pair<Int, String>>()
            for (iface in interfaces) {
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase()
                val priority = when {
                    name.startsWith("wlan") -> 1
                    name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 2
                    name.startsWith("eth") -> 3
                    else -> 4
                }
                for (addr in iface.inetAddresses.toList()) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (LanSecurityGuard.isAllowedPrivateIpv4Literal(ip)) {
                            candidates.add(priority to ip)
                        }
                    }
                }
            }
            candidates.minByOrNull { it.first }?.second.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }
}

class LanNsdHelper(context: Context) {
    private val nsdManager: NsdManager? = runCatching {
        context.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }.getOrNull()

    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null

    fun registerHostService(port: Int, deviceId: String) {
        val manager = nsdManager ?: return
        unregisterHostService()
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "${LanNetworkHelper.SERVICE_NAME_PREFIX}${deviceId.takeLast(4).ifBlank { "APP" }}"
            serviceType = LanNetworkHelper.SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo?) = Unit
            override fun onRegistrationFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
            override fun onServiceUnregistered(info: NsdServiceInfo?) = Unit
            override fun onUnregistrationFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
        }
        registrationListener = listener
        runCatching {
            manager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun unregisterHostService() {
        val manager = nsdManager ?: return
        val listener = registrationListener ?: return
        registrationListener = null
        runCatching { manager.unregisterService(listener) }
    }

    fun startDiscovery(
        onPeerFound: (DiscoveredLanPeer) -> Unit,
        onFinished: (String?) -> Unit = {},
    ) {
        val manager = nsdManager
        if (manager == null) {
            onFinished("Network discovery is unavailable on this device.")
            return
        }
        stopDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String?) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("_relate-me-sync")) return
                runCatching {
                    manager.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(info: NsdServiceInfo?, errorCode: Int) = Unit
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val host = info.host?.hostAddress.orEmpty()
                            val port = info.port
                            if (port in 1..65535 && LanSecurityGuard.isAllowedPrivateIpv4Literal(host)) {
                                onPeerFound(
                                    DiscoveredLanPeer(
                                        serviceName = info.serviceName ?: "Relate-Me Desktop",
                                        host = host,
                                        port = port
                                    )
                                )
                            }
                        }
                    })
                }
            }

            override fun onServiceLost(service: NsdServiceInfo?) = Unit
            override fun onDiscoveryStopped(serviceType: String?) = Unit
            override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                stopDiscovery()
                onFinished("Discovery failed (code $errorCode). Enter the Desktop URL manually.")
            }

            override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) = Unit
        }
        discoveryListener = listener
        runCatching {
            manager.discoverServices(LanNetworkHelper.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure { err ->
            discoveryListener = null
            onFinished(err.message ?: "Could not start local discovery.")
        }
    }

    fun stopDiscovery() {
        val manager = nsdManager ?: return
        val listener = discoveryListener ?: return
        discoveryListener = null
        runCatching { manager.stopServiceDiscovery(listener) }
    }
}
