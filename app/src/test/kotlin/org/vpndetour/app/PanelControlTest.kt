package org.vpndetour.app

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.provider.Settings
import android.service.quicksettings.Tile
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 29, 30, 31, 32, 33, 34, 35, 36, 37])
class PanelControlTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val store = PreferenceStore(application)

    private fun ready() {
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        store.endpoint = Endpoint("127.0.0.1", 12334)
        store.panelOn = true
    }

    private fun setProxy(value: String) =
        Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, value)

    private fun proxy() = Settings.Global.getString(application.contentResolver, Settings.Global.HTTP_PROXY)

    private fun control(): PanelControl =
        Robolectric.setupService(PanelControl::class.java).apply { onStartListening() }

    @Test
    fun `S4 the control is unavailable in Not ready`() {
        assertEquals(Tile.STATE_UNAVAILABLE, control().qsTile.state)
    }

    @Test
    fun `S4 the control is inactive in Off`() {
        ready()
        assertEquals(Tile.STATE_INACTIVE, control().qsTile.state)
    }

    @Test
    fun `S4 the control is active in On`() {
        ready()
        setProxy("127.0.0.1:12334")
        assertEquals(Tile.STATE_ACTIVE, control().qsTile.state)
    }

    @Test
    fun `S4 the control is active in Waiting`() {
        ready()
        store.waiting = true
        assertEquals(Tile.STATE_ACTIVE, control().qsTile.state)
    }

    @Test
    fun `S4 a tap switches Off to On`() {
        ready()
        val control = control()
        control.onClick()
        assertEquals("127.0.0.1:12334", proxy())
        assertEquals(Tile.STATE_ACTIVE, control.qsTile.state)
    }

    @Test
    fun `S4 a tap switches On to Off`() {
        ready()
        setProxy("127.0.0.1:12334")
        val control = control()
        control.onClick()
        assertEquals(Router.PROXY_OFF, proxy())
        assertEquals(Tile.STATE_INACTIVE, control.qsTile.state)
    }

    @Test
    fun `S4 a tap switches Waiting to Off`() {
        ready()
        store.waiting = true
        val control = control()
        control.onClick()
        assertEquals(Router.PROXY_OFF, proxy())
        assertEquals(Tile.STATE_INACTIVE, control.qsTile.state)
    }

    @Test
    fun `S4 a tap switches without opening the app`() {
        ready()
        control().onClick()
        assertEquals("127.0.0.1:12334", proxy())
        assertNull(shadowOf(application).nextStartedActivity)
    }

    @Test
    fun `S4 a tap while the setting is off does not change routing`() {
        ready()
        store.panelOn = false
        val control = control()
        control.onClick()
        assertNull(proxy())
        assertEquals(Tile.STATE_INACTIVE, control.qsTile.state)
    }

    @Test
    fun `S4 the setting stays on when the control is taken out in the panel editor`() {
        ready()
        control().onTileRemoved()
        assertTrue(PreferenceStore(application).panelOn)
    }

    @Test
    fun `S4 after installation the control is disabled`() {
        val component = ComponentName(application, PanelControl::class.java)
        assertFalse(application.packageManager.getServiceInfo(component, PackageManager.MATCH_DISABLED_COMPONENTS).enabled)
    }

    @Test
    fun `S4 the app's process start with the setting off disables the control`() {
        val component = ComponentName(application, PanelControl::class.java)
        application.packageManager.setComponentEnabledSetting(component, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        (application as DetourApp).onCreate()
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, application.packageManager.getComponentEnabledSetting(component))
    }

    @Test
    fun `S4 a tap switches without unlocking the device`() {
        ready()
        val control = control()
        shadowOf(control).setLocked(true)
        control.onClick()
        assertEquals("127.0.0.1:12334", proxy())
        assertTrue(control.isLocked)
    }

    @Test
    fun `S5 switching routing on with the control starts the service`() {
        ready()
        setProxy(Router.PROXY_OFF)
        control().onClick()
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
    }
}
