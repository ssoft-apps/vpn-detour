package org.vpndetour.app

import android.Manifest
import android.app.Application
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 32, 33, 37])
class AndroidPanelSystemTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val system = AndroidPanelSystem(application)
    private val component = ComponentName(application, PanelControl::class.java)

    @Test
    fun `S4 the control is enabled and disabled as a component`() {
        system.setControlEnabled(true)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, application.packageManager.getComponentEnabledSetting(component))
        system.setControlEnabled(false)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, application.packageManager.getComponentEnabledSetting(component))
    }

    @Test
    fun `S4 the tile list is the panel's secure setting`() {
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        assertNull(system.readTiles().getOrThrow())
        assertTrue(system.writeTiles("wifi,custom(org.vpndetour.app/.PanelControl)"))
        assertEquals("wifi,custom(org.vpndetour.app/.PanelControl)", Settings.Secure.getString(application.contentResolver, "sysui_qs_tiles"))
        assertEquals("wifi,custom(org.vpndetour.app/.PanelControl)", system.readTiles().getOrThrow())
    }

    @Test
    fun `S4 a request ending with the control added or already in the panel counts as added`() {
        assertTrue(isAdded(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED))
        assertTrue(isAdded(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED))
        assertFalse(isAdded(StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED))
        assertFalse(isAdded(StatusBarManager.TILE_ADD_REQUEST_ERROR_BAD_COMPONENT))
    }

    @Test
    fun `S4 no default tiles are offered where the system has none`() {
        assertNull(system.defaultTiles())
    }

    @Test
    fun `S4 the written entry names the control's component`() {
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        Settings.Secure.putString(application.contentResolver, "sysui_qs_tiles", "wifi")
        val setting = PanelSetting(
            object : PanelSystem by system {
                override val sdk = 32
            },
            FakePanelStore(),
            application.packageName,
            PanelControl::class.java.name,
        )
        setting.switchOn()
        assertEquals("wifi,custom(org.vpndetour.app/.PanelControl)", system.readTiles().getOrThrow())
        assertEquals(ComponentName.unflattenFromString("org.vpndetour.app/.PanelControl"), component)
    }
}
