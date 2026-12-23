package org.vpndetour.app

import android.Manifest
import android.app.Application
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 29, 30, 31, 32, 33, 34, 35, 36, 37])
class GlobalProxyTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val store = PreferenceStore(application)
    private val set = "127.0.0.1:12334"
    private var effective: String? = null

    @Before
    fun ready() {
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        store.endpoint = Endpoint("127.0.0.1", 12334)
        GlobalProxy.effective = { effective }
    }

    @After
    fun restore() {
        GlobalProxy.effective = ::effectiveProxy
    }

    private fun stored(key: String = Settings.Global.HTTP_PROXY) = Settings.Global.getString(application.contentResolver, key)

    private fun store(value: String) = Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, value)

    private fun state() = application.router().state()

    private fun pass() = ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)

    private fun on() {
        application.router().toggle()
        apply()
        pass()
    }

    private fun apply() {
        effective = set
        Settings.Global.putString(application.contentResolver, "global_http_proxy_host", "127.0.0.1")
        Settings.Global.putString(application.contentResolver, "global_http_proxy_port", "12334")
    }

    private fun restart() {
        effective = null
        val boot = Settings.Global.getInt(application.contentResolver, Settings.Global.BOOT_COUNT, 0)
        Settings.Global.putInt(application.contentResolver, Settings.Global.BOOT_COUNT, boot + 1)
    }

    private fun startProcess() = (application as DetourApp).onCreate()

    @Test
    fun `S2 the proxy stays in the settings until Android has applied it`() {
        application.router().toggle()
        pass()
        assertEquals(set, stored())
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S2 the same proxy of the current network does not count as applied`() {
        effective = set
        application.router().toggle()
        pass()
        assertEquals(set, stored())
        apply()
        pass()
        assertEquals("", stored())
    }

    @Test
    fun `S2 a proxy Android already holds is erased although Android does not record it again`() {
        on()
        application.router().toggle()
        application.router().toggle()
        ShadowLooper.idleMainLooper(15, TimeUnit.SECONDS)
        assertEquals("", stored())
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S2 once Android has applied the proxy, the settings hold nothing of it and the state is On`() {
        on()
        assertEquals("", stored())
        assertEquals("", stored("global_http_proxy_host"))
        assertEquals("0", stored("global_http_proxy_port"))
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S2 switching off before Android has applied the proxy leaves it cleared`() {
        application.router().toggle()
        application.router().toggle()
        apply()
        pass()
        assertEquals(Router.PROXY_OFF, stored())
        assertEquals(RoutingState.OFF, state())
    }

    @Test
    fun `S2 when the process starts after a restart, the proxy is set again if routing was on`() {
        on()
        restart()
        assertEquals(RoutingState.OFF, state())
        startProcess()
        assertEquals(set, stored())
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S2 when the process starts after a restart, the proxy is not set if routing was off`() {
        on()
        application.router().toggle()
        store("")
        restart()
        startProcess()
        assertEquals("", stored())
        assertEquals(RoutingState.OFF, state())
    }

    @Test
    fun `S1 after a restart Waiting stays Waiting`() {
        on()
        application.router().fallBack()
        restart()
        startProcess()
        assertEquals(RoutingState.WAITING, state())
        assertEquals(Router.PROXY_OFF, stored())
    }

    @Test
    fun `S2 when the process starts without a restart, the proxy is not set again`() {
        on()
        startProcess()
        assertEquals("", stored())
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S2 a set address and port still in the settings are erased when the process starts`() {
        store(set)
        apply()
        startProcess()
        pass()
        assertEquals("", stored())
        assertEquals(RoutingState.ON, state())
    }

    @Test
    fun `S1 a proxy set outside the app is Off and is not replaced after a restart`() {
        on()
        store("10.0.0.1:8080")
        assertEquals(RoutingState.OFF, state())
        restart()
        startProcess()
        assertEquals("10.0.0.1:8080", stored())
        assertNull(store.ownProxy)
    }

    @Test
    fun `S1 a proxy that only the current network sets is Off`() {
        effective = set
        assertEquals(RoutingState.OFF, state())
    }

    @Test
    fun `S1 without the permission the process start changes nothing`() {
        on()
        restart()
        shadowOf(application).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        startProcess()
        assertEquals("", stored())
    }

    @Test
    fun `S3 a changed address and port take effect in On after the settings were erased`() {
        on()
        application.router().save("127.0.0.1", "7890")
        assertEquals("127.0.0.1:7890", stored())
        assertEquals(RoutingState.ON, state())
    }
}
