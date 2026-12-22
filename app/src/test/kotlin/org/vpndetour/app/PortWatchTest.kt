package org.vpndetour.app

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowNsdManager
import java.net.InetAddress
import java.net.ServerSocket

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 31, 32, 33, 34, 35, 36, 37])
class PortWatchTest {
    private val questions = mutableMapOf<String, NsdManager.ResolveListener>()
    private val ports = mutableListOf<Int>()
    private val watch = PortWatch({ service, listener -> questions[service.serviceName] = listener }, { _, port -> port == LIVE }, ports::add)

    private fun service(name: String, port: Int = 0, address: InetAddress = InetAddress.getLoopbackAddress()) = NsdServiceInfo().apply {
        serviceName = name
        this.port = port
        host = address
    }

    private fun answer(name: String, port: Int) = questions.getValue(name).onServiceResolved(service(name, port))

    @Test
    fun `a stale port beside the live one is passed over`() {
        watch.onServiceFound(service("adb"))
        watch.onServiceFound(service("adb (2)"))
        answer("adb", STALE)
        answer("adb (2)", LIVE)
        assertEquals(listOf(LIVE), ports)
    }

    @Test
    fun `only the loss of the reported port is reported`() {
        watch.onServiceFound(service("adb"))
        watch.onServiceFound(service("adb (2)"))
        answer("adb (2)", LIVE)
        watch.onServiceLost(service("adb"))
        assertEquals(listOf(LIVE), ports)
        watch.onServiceLost(service("adb (2)"))
        assertEquals(listOf(LIVE, PortWatch.NO_PORT), ports)
    }

    @Test
    fun `an unanswered question reports nothing`() {
        watch.onServiceFound(service("adb"))
        questions.getValue("adb").onResolveFailed(service("adb"), NsdManager.FAILURE_ALREADY_ACTIVE)
        assertEquals(emptyList<Int>(), ports)
    }

    @Test
    @Config(shadows = [OneQuestionPerClient::class])
    fun `the live port is found though a client may ask only one question at a time`() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { live ->
            OneQuestionPerClient.announced = listOf(service("adb", freePort()), service("adb (2)", live.localPort))
            watchPort(ApplicationProvider.getApplicationContext(), CONNECT_SERVICE, ports::add).close()
            assertEquals(listOf(live.localPort), ports)
        }
    }

    @Test
    @Config(shadows = [OneQuestionPerClient::class])
    fun `a port of another device is passed over`() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { live ->
            val another = InetAddress.getByName("192.0.2.1")
            OneQuestionPerClient.announced = listOf(service("another", ANOTHER, another), service("adb", live.localPort))
            watchPort(ApplicationProvider.getApplicationContext(), CONNECT_SERVICE, ports::add).close()
            assertEquals(listOf(live.localPort), ports)
        }
    }

    private fun freePort() = ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { it.localPort }

    private companion object {
        const val LIVE = 43257
        const val STALE = 37843
        const val ANOTHER = 5555
    }
}

/** Android 11: a client gets [NsdManager.FAILURE_ALREADY_ACTIVE] for a question asked before the previous one is answered. */
@Implements(NsdManager::class)
class OneQuestionPerClient : ShadowNsdManager() {
    private var asked = false

    @Implementation
    override fun discoverServices(type: String, protocol: Int, listener: NsdManager.DiscoveryListener) = announced.forEach(listener::onServiceFound)

    @Implementation
    override fun stopServiceDiscovery(listener: NsdManager.DiscoveryListener) = Unit

    @Implementation
    override fun resolveService(service: NsdServiceInfo, listener: NsdManager.ResolveListener) {
        if (asked) return listener.onResolveFailed(service, NsdManager.FAILURE_ALREADY_ACTIVE)
        asked = true
        listener.onServiceResolved(service)
    }

    companion object {
        var announced = emptyList<NsdServiceInfo>()
    }
}
