package org.vpndetour.app

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.AbstractExecutorService
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28, 29, 30, 31, 32, 33, 34, 35, 36, 37])
class WatchServiceTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val store = PreferenceStore(application)
    private val attempts = mutableListOf<Endpoint>()
    private var reachable = true

    @Before
    fun probe() {
        WatchService.probe = { endpoint ->
            attempts += endpoint
            reachable
        }
        WatchService.executorFactory = { DirectExecutor() }
    }

    private val foreground = WatchService.enterForeground

    @After
    fun restore() {
        WatchService.probe = ::reachable
        WatchService.executorFactory = { java.util.concurrent.Executors.newSingleThreadExecutor() }
        WatchService.running = false
        WatchService.enterForeground = foreground
    }

    private fun ready() {
        shadowOf(application).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS)
        store.endpoint = Endpoint("127.0.0.1", 12334)
    }

    private fun setProxy(value: String) =
        Settings.Global.putString(application.contentResolver, Settings.Global.HTTP_PROXY, value)

    private fun on() {
        ready()
        setProxy("127.0.0.1:12334")
    }

    private fun waiting() {
        ready()
        setProxy(Router.PROXY_OFF)
        store.waiting = true
    }

    private fun start(): WatchService =
        Robolectric.buildService(WatchService::class.java, Intent(application, WatchService::class.java)).create().startCommand(0, 1).get()

    private fun WatchService.notification(): Notification? = shadowOf(this).lastForegroundNotification

    private fun channel(id: String) = application.getSystemService(NotificationManager::class.java).getNotificationChannel(id)

    @Test
    fun `S5 in On the notification shows the app's icon with the address and port`() {
        on()
        val notification = start().notification()!!
        assertEquals(R.drawable.ic_tile, notification.smallIcon.resId)
        assertEquals("127.0.0.1:12334", notification.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test
    fun `the notification is not deferred on Android 12 and newer`() {
        assumeTrue(Build.VERSION.SDK_INT >= 31)
        on()
        val behavior = Notification::class.java.getDeclaredField("mFgsDeferBehavior").apply { isAccessible = true }
        assertEquals(Notification.FOREGROUND_SERVICE_IMMEDIATE, behavior.getInt(start().notification()))
    }

    @Test
    fun `S5 in Waiting the notification shows a different icon with the message why routing is off`() {
        waiting()
        val notification = start().notification()!!
        assertEquals(R.drawable.ic_waiting, notification.smallIcon.resId)
        assertEquals(application.getString(R.string.notification_waiting), notification.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun `S5 in Off and Not ready the service does not run and the status bar shows nothing of the app`() {
        val service = start()
        assertTrue(shadowOf(service).isStoppedBySelf)
        assertTrue(shadowOf(service).isForegroundStopped)
        ready()
        val off = start()
        assertTrue(shadowOf(off).isStoppedBySelf)
        assertTrue(shadowOf(off).isForegroundStopped)
    }

    @Test
    fun `S5 the app may connect to the set address and port`() {
        val info = application.packageManager.getPackageInfo(application.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        assertTrue(info.requestedPermissions!!.contains(Manifest.permission.INTERNET))
    }

    @Test
    fun `S5 the service tries to connect to the set address and port every 5 seconds`() {
        on()
        start()
        ShadowLooper.idleMainLooper(4_900, TimeUnit.MILLISECONDS)
        assertEquals(0, attempts.size)
        ShadowLooper.idleMainLooper(100, TimeUnit.MILLISECONDS)
        assertEquals(listOf(Endpoint("127.0.0.1", 12334)), attempts)
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertEquals(2, attempts.size)
    }

    @Test
    fun `S5 with the notification turned off the service runs`() {
        createChannels(application)
        application.getSystemService(NotificationManager::class.java).createNotificationChannel(
            android.app.NotificationChannel(WatchService.CHANNEL_STATE, "", NotificationManager.IMPORTANCE_NONE),
        )
        on()
        val service = start()
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertEquals(1, attempts.size)
    }

    @Test
    fun `S5 with the app's notifications turned off the service runs`() {
        shadowOf(application.getSystemService(NotificationManager::class.java)).setNotificationsEnabled(false)
        on()
        val service = start()
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertEquals(1, attempts.size)
    }

    @Test
    fun `S5 when Android refuses to start the service the state becomes Off`() {
        on()
        val refusing = object : android.content.ContextWrapper(application) {
            override fun startForegroundService(service: Intent?) = throw IllegalStateException()
        }
        refusing.syncWatch()
        assertEquals(RoutingState.OFF, application.router().state())
        assertTrue(application.router().refused())
    }

    @Test
    fun `S5 when Android refuses to keep the service in the foreground the state becomes Off`() {
        waiting()
        WatchService.enterForeground = { _, _ -> throw IllegalStateException() }
        val service = start()
        assertEquals(RoutingState.OFF, application.router().state())
        assertTrue(application.router().refused())
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `S5 without the permission to show notifications the service runs`() {
        on()
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val service = start()
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertEquals(1, attempts.size)
    }

    @Test
    fun `S5 in On or Waiting the service keeps running`() {
        on()
        assertFalse(shadowOf(start()).isStoppedBySelf)
        waiting()
        assertFalse(shadowOf(start()).isStoppedBySelf)
    }

    @Test
    fun `S5 the notification makes no sound`() {
        createChannels(application)
        on()
        assertEquals(WatchService.CHANNEL_STATE, start().notification()!!.channelId)
        assertNull(channel(WatchService.CHANNEL_STATE).sound)
    }

    @Test
    fun `S5 when the VPN client stops the notification says that routing is off`() {
        on()
        val service = start()
        reachable = false
        ShadowLooper.idleMainLooper(35, TimeUnit.SECONDS)
        val notification = service.notification()!!
        assertEquals(R.drawable.ic_waiting, notification.smallIcon.resId)
        assertEquals(application.getString(R.string.notification_waiting), notification.extras.getString(Notification.EXTRA_TITLE))
    }

    @Test
    fun `S5 a dismissed notification is shown again`() {
        on()
        val service = start()
        val notification = service.notification()!!
        val again = shadowOf(notification.deleteIntent).savedIntent
        assertEquals(WatchService::class.java.name, again.component!!.className)
        assertTrue(shadowOf(notification.deleteIntent).isServiceIntent)
        service.onStartCommand(again, 0, 2)
        assertTrue(notification !== service.notification())
    }

    @Test
    fun `S5 a service already stopped does not act on an attempt still running`() {
        val held = HeldExecutor()
        WatchService.executorFactory = { held }
        reachable = false
        on()
        val controller = Robolectric.buildService(WatchService::class.java, Intent(application, WatchService::class.java)).create().startCommand(0, 1)
        repeat(5) {
            ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
            held.runAll()
            ShadowLooper.idleMainLooper()
        }
        ShadowLooper.idleMainLooper(5, TimeUnit.SECONDS)
        controller.destroy()
        held.runAll()
        ShadowLooper.idleMainLooper()
        assertEquals("127.0.0.1:12334", Settings.Global.getString(application.contentResolver, Settings.Global.HTTP_PROXY))
        assertFalse(store.waiting)
    }

    @Test
    fun `S5 a new attempt does not start while one is running`() {
        val held = HeldExecutor()
        WatchService.executorFactory = { held }
        on()
        start()
        ShadowLooper.idleMainLooper(15, TimeUnit.SECONDS)
        assertEquals(1, held.submitted)
    }

    @Test
    fun `S5 the service starts once routing is on`() {
        ready()
        setProxy(Router.PROXY_OFF)
        application.router().toggle()
        application.syncWatch()
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
    }

    @Test
    fun `S5 switching routing off stops the service`() {
        on()
        val service = start()
        application.router().toggle()
        application.syncWatch()
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
        service.onStartCommand(null, 0, 2)
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `S5 the start of the device and an update of the app start the service in On`() {
        on()
        WatchStarter().onReceive(application, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
        WatchStarter().onReceive(application, Intent(Intent.ACTION_MY_PACKAGE_REPLACED))
        assertEquals(WatchService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
    }
}

class HeldExecutor : AbstractExecutorService() {
    private val held = mutableListOf<Runnable>()
    var submitted = 0

    fun runAll() {
        val now = held.toList()
        held.clear()
        now.forEach { it.run() }
    }

    override fun execute(command: Runnable) {
        submitted++
        held += command
    }

    override fun shutdown() = Unit

    override fun shutdownNow(): MutableList<Runnable> = mutableListOf()

    override fun isShutdown() = false

    override fun isTerminated() = false

    override fun awaitTermination(timeout: Long, unit: TimeUnit) = true
}

class DirectExecutor : AbstractExecutorService() {
    private var shut = false

    override fun execute(command: Runnable) = command.run()

    override fun shutdown() {
        shut = true
    }

    override fun shutdownNow(): MutableList<Runnable> {
        shut = true
        return mutableListOf()
    }

    override fun isShutdown() = shut

    override fun isTerminated() = shut

    override fun awaitTermination(timeout: Long, unit: TimeUnit) = true
}
