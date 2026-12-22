package org.vpndetour.app

import android.Manifest
import android.app.NotificationManager
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 29, 30, 31, 32, 33, 34, 35, 36, 37])
class SetupScreenTest {
    private val application = ApplicationProvider.getApplicationContext<DetourApp>()
    private val store = PreferenceStore(application)
    private val system = FakeSetupSystem()

    @Before
    fun fakes() {
        store.notificationsAsked = true
        store.offerAnswered = true
        application.setup = Setup(system, store, application::showSetupEnd)
    }

    private fun open() = Robolectric.buildActivity(MainActivity::class.java).setup().get()

    private fun allow() = shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS, "android.permission.ACCESS_LOCAL_NETWORK")

    private fun grant() = shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)

    private fun MainActivity.button() = findViewById<Button>(R.id.setup)

    private fun MainActivity.shown(id: Int) = findViewById<TextView>(id).takeIf { it.visibility == View.VISIBLE }?.text?.toString()

    private fun setupRunnable() = assumeTrue(Build.VERSION.SDK_INT >= 30)

    @Test
    fun `S3 the screen offers the setup on Android 11 and newer and says why not on older ones`() {
        val screen = open()
        val possible = Build.VERSION.SDK_INT >= 30
        assertEquals(if (possible) View.VISIBLE else View.GONE, screen.button().visibility)
        assertEquals(if (possible) null else "Setup without a computer requires Android 11 or newer", screen.shown(R.id.setup_message))
    }

    @Test
    fun `S3 the command says what it needs`() {
        val card = open().findViewById<ViewGroup>(R.id.grant)
        val texts = (0 until card.childCount).map(card::getChildAt).filter { it.isShown }.filterIsInstance<TextView>().map { it.text }
        assertTrue(texts.any { "USB debugging" in it && "adb" in it })
    }

    @Test
    fun `S8 with the permission the screen has no button`() {
        grant()
        assertFalse(open().button().isShown)
    }

    @Test
    fun `S8 the button starts the setup and opens the settings of the first step`() {
        setupRunnable()
        allow()
        val screen = open()
        screen.button().performClick()
        assertTrue(application.setup.running)
        assertEquals(SetupService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
        assertEquals(application.stepSettings(SetupStep.DEVELOPER_MODE)!!.action, shadowOf(screen).nextStartedActivity.action)
        assertEquals("Cancel setup", screen.button().text)
    }

    @Test
    fun `S8 the same button cancels the setup, but not by a double tap`() {
        setupRunnable()
        allow()
        val screen = open()
        screen.button().performClick()
        assertFalse(screen.button().isEnabled)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        assertTrue(screen.button().isEnabled)
        screen.button().performClick()
        assertFalse(application.setup.running)
        assertEquals(SetupService::class.java.name, shadowOf(application).nextStoppedService.component!!.className)
        assertEquals("Set up", screen.button().text)
        assertNull(screen.shown(R.id.setup_message))
    }

    @Test
    fun `S8 the setup first asks for the permissions it does not have`() {
        setupRunnable()
        val screen = open()
        screen.button().performClick()
        val asked = buildList {
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
        }
        val request = shadowOf(screen).lastRequestedPermission
        if (asked.isEmpty()) {
            assertNull(request)
            assertTrue(application.setup.running)
            return
        }
        assertEquals(asked, request.requestedPermissions.toList())
        assertFalse(application.setup.running)
        allow()
        screen.onRequestPermissionsResult(request.requestCode, request.requestedPermissions, IntArray(asked.size) { PackageManager.PERMISSION_GRANTED })
        assertTrue(application.setup.running)
    }

    @Test
    fun `S8 without what the setup needs the screen shows the reason and opens nothing`() {
        setupRunnable()
        allow()
        val reasons = mapOf<String, (Boolean) -> Unit>(
            "The setup failed: the device is not connected to Wi-Fi" to { system.wifi = it },
            "The setup failed: access to the local network is not allowed" to { system.localNetwork = it },
            "The setup failed: the notification for entering the code is turned off" to { system.notification = it },
        )
        val screen = open()
        for ((reason, change) in reasons) {
            change(false)
            ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
            screen.button().performClick()
            assertEquals(reason, screen.shown(R.id.setup_message))
            assertNull(shadowOf(screen).nextStartedActivity)
            assertNull(shadowOf(application).nextStartedService)
            change(true)
        }
        assertEquals(View.VISIBLE, screen.findViewById<View>(R.id.grant_command).visibility)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        screen.button().performClick()
        assertNull(screen.shown(R.id.setup_message))
    }

    @Test
    fun `S8 the screen follows the setup while it is shown`() {
        setupRunnable()
        allow()
        val screen = open()
        screen.button().performClick()
        application.setup.fail(SetupFailure.NOT_GRANTED)
        assertEquals("The setup failed: the permission could not be granted", screen.shown(R.id.setup_message))
        assertEquals("Set up", screen.button().text)
    }

    @Test
    fun `S8 the notification of the ended setup is gone when the setup is started again`() {
        setupRunnable()
        allow()
        application.showSetupEnd(SetupFailure.NOT_GRANTED)
        open().button().performClick()
        val notifications = shadowOf(application.getSystemService(NotificationManager::class.java))
        assertNull(notifications.getNotification(SetupService.END_NOTIFICATION_ID))
    }

    @Test
    fun `S8 the screen names what was off before the setup and is on`() {
        assertNull(open().shown(R.id.left_on))
        system.on += setOf(DebugSetting.DEVELOPER_MODE, DebugSetting.WIRELESS_DEBUGGING)
        store.offBefore = DebugSetting.entries.toSet()
        val message = "The following was off before the setup and can now be turned off again in the device settings: developer mode, wireless debugging."
        assertEquals(message, open().shown(R.id.left_on))
        grant()
        assertEquals(message, open().shown(R.id.left_on))
        system.on.clear()
        assertNull(open().shown(R.id.left_on))
    }

    @Test
    fun `S8 the setup fails and opens nothing when Android refuses to start the service`() {
        setupRunnable()
        allow()
        val screen = open()
        val refusing = object : ContextWrapper(screen.baseContext) {
            override fun startForegroundService(service: Intent?) = throw IllegalStateException("refused")
        }
        ReflectionHelpers.setField(ContextWrapper::class.java, screen, "mBase", refusing)
        screen.button().performClick()
        assertEquals("The setup failed: the device stopped the setup", screen.shown(R.id.setup_message))
        assertNull(shadowOf(screen).nextStartedActivity)
    }

    @Test
    fun `S8 a setup during which the process ends leaves neither a notification nor a reason`() {
        application.setup.start()
        val next = Setup(system, PreferenceStore(application), application::showSetupEnd)
        assertFalse(next.running)
        assertNull(next.failure)
        assertNull(shadowOf(application.getSystemService(NotificationManager::class.java)).getNotification(SetupService.END_NOTIFICATION_ID))
    }

    @Test
    fun `S8 the answer to the permission request decides whether the setup starts`() {
        assumeTrue(Build.VERSION.SDK_INT >= 33)
        val screen = open()
        screen.button().performClick()
        val request = shadowOf(screen).lastRequestedPermission
        screen.onRequestPermissionsResult(request.requestCode, emptyArray(), intArrayOf())
        assertFalse(application.setup.running)
        assertNull(screen.shown(R.id.setup_message))
        system.notification = false
        val refused = IntArray(request.requestedPermissions.size) { PackageManager.PERMISSION_DENIED }
        screen.onRequestPermissionsResult(request.requestCode, request.requestedPermissions, refused)
        assertFalse(application.setup.running)
        assertEquals(
            "The setup failed: the notification for entering the code is turned off",
            screen.shown(R.id.setup_message),
        )
    }

    @Test
    fun `the system settings list the notification of the setup only where the setup is possible`() {
        val channel = application.getSystemService(NotificationManager::class.java).getNotificationChannel(SetupService.CHANNEL_SETUP)
        assertEquals(Build.VERSION.SDK_INT >= 30, channel != null)
    }
}
