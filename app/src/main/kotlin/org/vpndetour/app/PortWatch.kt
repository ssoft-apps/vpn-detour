package org.vpndetour.app

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

internal const val PAIRING_SERVICE = "_adb-tls-pairing._tcp"
internal const val CONNECT_SERVICE = "_adb-tls-connect._tcp"

/** Reports the live ports which the debugging tools of this device announce, and [NO_PORT] when the one reported last is gone. */
internal class PortWatch(
    private val resolve: (NsdServiceInfo, NsdManager.ResolveListener) -> Unit,
    private val live: (InetAddress, Int) -> Boolean,
    private val onPort: (Int) -> Unit,
) : NsdManager.DiscoveryListener {
    private var reported: String? = null

    override fun onServiceFound(service: NsdServiceInfo) = resolve(
        service,
        object : NsdManager.ResolveListener {
            @Suppress("DEPRECATION")
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                if (live(resolved.host ?: return, resolved.port)) report(service.serviceName, resolved.port)
            }

            override fun onResolveFailed(service: NsdServiceInfo, errorCode: Int) = Unit
        },
    )

    @Synchronized
    override fun onServiceLost(service: NsdServiceInfo) {
        if (service.serviceName == reported) report(null, NO_PORT)
    }

    @Synchronized
    private fun report(name: String?, port: Int) {
        reported = name
        onPort(port)
    }

    override fun onDiscoveryStarted(type: String) = Unit

    override fun onDiscoveryStopped(type: String) = Unit

    override fun onStartDiscoveryFailed(type: String, errorCode: Int) = Unit

    override fun onStopDiscoveryFailed(type: String, errorCode: Int) = Unit

    companion object {
        const val NO_PORT = -1
    }
}

internal fun watchPort(context: Context, service: String, onPort: (Int) -> Unit): AutoCloseable {
    val manager = context.getSystemService(NsdManager::class.java)
    val watch = PortWatch({ found, listener -> context.resolveApart(found, listener) }, ::isLiveHere, onPort)
    manager.discoverServices(service, NsdManager.PROTOCOL_DNS_SD, watch)
    return AutoCloseable {
        try {
            manager.stopServiceDiscovery(watch)
        } catch (e: IllegalArgumentException) {
            // Thrown when the discovery failed to start.
        }
    }
}

internal fun awaitPort(context: Context, service: String, millis: Long): Int? {
    val ports = LinkedBlockingQueue<Int>()
    return watchPort(context, service) { if (it != PortWatch.NO_PORT) ports.put(it) }.use { ports.poll(millis, TimeUnit.MILLISECONDS) }
}

// Android 11 refuses a client a second question while the first has no answer, and a context of its own makes a client of its own.
@Suppress("DEPRECATION")
private fun Context.resolveApart(service: NsdServiceInfo, listener: NsdManager.ResolveListener) =
    createConfigurationContext(resources.configuration).getSystemService(NsdManager::class.java).resolveService(service, listener)

private fun isLiveHere(host: InetAddress, port: Int) = isOfThisDevice(host) && isTaken(host, port)

private fun isOfThisDevice(host: InetAddress) = try {
    NetworkInterface.getByInetAddress(host) != null
} catch (e: SocketException) {
    false
}

private fun isTaken(host: InetAddress, port: Int) = try {
    ServerSocket().use { it.bind(InetSocketAddress(host, port)) }
    false
} catch (e: IOException) {
    true
}
