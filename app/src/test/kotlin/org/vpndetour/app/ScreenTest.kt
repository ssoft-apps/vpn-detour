package org.vpndetour.app

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 29, 30, 31, 32, 33, 34, 35, 36, 37])
class ScreenTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()

    private fun grant() = shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

    private fun proxy() = Settings.Global.getString(application.contentResolver, Settings.Global.HTTP_PROXY)

    private fun open(): ActivityController<MainActivity> = Robolectric.buildActivity(MainActivity::class.java).setup()

    private fun ActivityController<MainActivity>.text(id: Int) = get().findViewById<TextView>(id).text.toString()

    private fun ActivityController<MainActivity>.routing() = get().findViewById<Switch>(R.id.routing)

    private fun ActivityController<MainActivity>.save(host: String, port: String) {
        get().findViewById<EditText>(R.id.address).setText(host)
        get().findViewById<EditText>(R.id.port).setText(port)
        get().findViewById<Button>(R.id.save).performClick()
    }

    private fun ActivityController<MainActivity>.hint() = get().findViewById<TextView>(R.id.client_hint)

    private fun ready(): ActivityController<MainActivity> {
        grant()
        return open().apply { save("127.0.0.1", "12334") }
    }

    @Test
    fun `S3 without the permission the screen shows the grant command and nothing can be switched`() {
        val screen = open()
        assertEquals(View.VISIBLE, screen.get().findViewById<View>(R.id.grant).visibility)
        assertEquals(
            "adb shell pm grant org.vpndetour.app android.permission.WRITE_SECURE_SETTINGS",
            screen.text(R.id.grant_command),
        )
        assertEquals("Not set up", screen.text(R.id.state))
        assertFalse(screen.routing().isEnabled)
    }

    @Test
    fun `S1 with the permission and no address and port the state is Not ready`() {
        grant()
        val screen = open()
        assertEquals(View.GONE, screen.get().findViewById<View>(R.id.grant).visibility)
        assertEquals("Not set up", screen.text(R.id.state))
        assertFalse(screen.routing().isEnabled)
    }

    @Test
    fun `S3 the screen follows routing switched elsewhere while the screen is shown`() {
        val screen = ready()
        application.router().toggle()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("On", screen.text(R.id.state))
        assertTrue(screen.routing().isChecked)
        application.router().toggle()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Off", screen.text(R.id.state))
        assertFalse(screen.routing().isChecked)
    }

    @Test
    fun `S5 the screen says routing can be switched on manually until it is switched on`() {
        val screen = ready()
        application.router().toggle()
        application.router().giveUp()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("Off. Routing can be switched on manually", screen.text(R.id.state))
        screen.routing().performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals("On", screen.text(R.id.state))
    }

    @Test
    fun `S3 a valid address and port are saved with a message and the state becomes Off`() {
        val screen = ready()
        assertEquals("Saved", ShadowToast.getTextOfLatestToast())
        assertEquals("Off", screen.text(R.id.state))
        assertTrue(screen.routing().isEnabled)
        assertFalse(screen.routing().isChecked)
    }

    @Test
    fun `S3 an invalid value is refused with a message and nothing is saved`() {
        val screen = ready()
        screen.save("::1", "12334")
        assertEquals("Not saved. Address: a host name or an IPv4 address; port: 1 to 65535", ShadowToast.getTextOfLatestToast())
        val reopened = open()
        assertEquals("127.0.0.1", reopened.text(R.id.address))
    }

    @Test
    fun `S3 until an address and a port are saved the screen fills in the address of the device and says what to enter`() {
        grant()
        val screen = open()
        assertEquals("127.0.0.1", screen.text(R.id.address))
        assertEquals("", screen.text(R.id.port))
        assertEquals(View.VISIBLE, screen.hint().visibility)
        assertEquals(
            "If the VPN client runs on this device, keep the address 127.0.0.1. " +
                "Enter the HTTP proxy port shown in the settings of the VPN client.",
            screen.hint().text.toString(),
        )
        screen.get().findViewById<EditText>(R.id.port).setText("8080")
        assertEquals(View.VISIBLE, screen.hint().visibility)
        screen.save("192.0.2.1", "8080")
        assertEquals(View.GONE, screen.hint().visibility)
        val reopened = open()
        assertEquals("192.0.2.1", reopened.text(R.id.address))
        assertEquals(View.GONE, reopened.hint().visibility)
    }

    @Test
    fun `S3 the screen shows the saved address and port`() {
        ready()
        val screen = open()
        assertEquals("127.0.0.1", screen.text(R.id.address))
        assertEquals("12334", screen.text(R.id.port))
    }

    @Test
    fun `S3 Save is active only for values that differ from the saved ones`() {
        val screen = ready()
        val save = screen.get().findViewById<Button>(R.id.save)
        assertFalse(save.isEnabled)
        screen.get().findViewById<EditText>(R.id.port).setText("8080")
        assertTrue(save.isEnabled)
    }

    @Test
    fun `S2 the switch turns routing on and off through the system-wide proxy`() {
        val screen = ready()
        screen.routing().performClick()
        assertEquals("127.0.0.1:12334", proxy())
        assertEquals("On", screen.text(R.id.state))
        screen.routing().performClick()
        assertEquals(Router.PROXY_OFF, proxy())
        assertEquals("Off", screen.text(R.id.state))
    }

    @Test
    fun `S3 a changed address and port take effect at once in On`() {
        val screen = ready()
        screen.routing().performClick()
        screen.save("10.0.0.2", "8080")
        assertEquals("10.0.0.2:8080", proxy())
    }

    @Test
    fun `S1 a change of the proxy made outside the app shows in the app`() {
        val screen = ready()
        Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, "127.0.0.1:12334")
        screen.pause().resume()
        assertEquals("On", screen.text(R.id.state))
        assertTrue(screen.routing().isChecked)
    }

    @Test
    fun `S1 after a restart the state Waiting stays`() {
        ready()
        PreferenceStore(application).waiting = true
        assertEquals("Off: the VPN client is not responding", open().text(R.id.state))
    }

    @Test
    fun `S1 a recreated screen does not switch routing back after an outside change`() {
        val screen = ready()
        screen.routing().performClick()
        Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, Router.PROXY_OFF)
        screen.recreate()
        assertEquals(Router.PROXY_OFF, proxy())
        assertEquals("Off", screen.text(R.id.state))
    }

    @Test
    fun `S2 the app declares no VPN service`() {
        val services = application.packageManager
            .getPackageInfo(application.packageName, PackageManager.GET_SERVICES).services.orEmpty()
        assertTrue(services.none { it.permission == Manifest.permission.BIND_VPN_SERVICE })
    }

    @Test
    fun `S3 the notification permission is asked for once on Android 13 and newer`() {
        val first = shadowOf(open().get()).lastRequestedPermission
        val second = shadowOf(open().get()).lastRequestedPermission
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), first.requestedPermissions.toList())
        } else {
            assertNull(first)
        }
        assertNull(second)
    }

    private fun texts(view: View): List<TextView> = when (view) {
        is TextView -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { texts(view.getChildAt(it)) }
        else -> emptyList()
    }

    @Test
    @Config(qualifiers = "ru")
    fun `S6 every text of the screen is in Russian when the device is in Russian`() {
        val screen = open()
        val shown = texts(screen.get().findViewById(android.R.id.content))
            .filter { it.id != R.id.grant_command }
            .map { it.text.toString() }
            .filter { text -> text.any { it.isLetter() } }
        assertTrue(shown.isNotEmpty())
        assertTrue(shown.toString(), shown.all { it.isRussian() })
        val ready = ready()
        val messages = mutableListOf(ShadowToast.getTextOfLatestToast(), ready.text(R.id.state))
        ready.routing().performClick()
        messages += ready.text(R.id.state)
        ready.save("::1", "1")
        messages += ShadowToast.getTextOfLatestToast()
        PreferenceStore(application).waiting = true
        Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, Router.PROXY_OFF)
        ready.pause().resume()
        messages += ready.text(R.id.state)
        assertTrue(messages.toString(), messages.all { it.isRussian() })
    }

    private fun String.isRussian() = any { it in 'а'..'я' || it in 'А'..'Я' }

    @Test
    @Config(qualifiers = "de")
    fun `S6 the screen is in English in any other language`() {
        val screen = ready()
        assertEquals("Off", screen.text(R.id.state))
    }

    @Test
    fun `S3 the status bar setting is below the panel setting and its message`() {
        val screen = open()
        val row = screen.get().findViewById<View>(R.id.status_bar_row)
        val message = screen.get().findViewById<View>(R.id.panel_message)
        val parent = row.parent as ViewGroup
        assertTrue(parent.indexOfChild(row) > parent.indexOfChild(message))
    }

    @Test
    fun `S3 the status bar setting is on while the user lets the notification show`() {
        createChannels(application)
        val screen = open()
        assertEquals(View.VISIBLE, screen.get().findViewById<View>(R.id.status_bar_row).visibility)
        assertTrue(screen.get().findViewById<Switch>(R.id.status_bar).isChecked)
        val manager = application.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(WatchService.CHANNEL_STATE, "", NotificationManager.IMPORTANCE_NONE),
        )
        assertFalse(open().get().findViewById<Switch>(R.id.status_bar).isChecked)
    }

    @Test
    fun `S3 the status bar setting is off while the app's notifications are off`() {
        createChannels(application)
        shadowOf(application.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        assertFalse(open().get().findViewById<Switch>(R.id.status_bar).isChecked)
    }

    @Test
    fun `S3 switching the status bar setting, by a tap or a drag, opens the system settings of the notification`() {
        createChannels(application)
        val screen = open()
        val setting = screen.get().findViewById<Switch>(R.id.status_bar)
        setting.isChecked = false
        val opened = shadowOf(application).nextStartedActivity
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, opened.action)
        assertEquals(application.packageName, opened.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertEquals(WatchService.CHANNEL_STATE, opened.getStringExtra(Settings.EXTRA_CHANNEL_ID))
        assertTrue(setting.isChecked)
    }

    @Test
    fun `S5 switching routing on from the screen starts the service`() {
        val screen = ready()
        shadowOf(application).clearStartedServices()
        screen.routing().performClick()
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
    }
}
