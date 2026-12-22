package org.vpndetour.app

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowNetworkCapabilities
import java.security.KeyPairGenerator
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 31, 32, 33, 34, 35, 36, 37])
class SetupServiceTest {
    private val application = ApplicationProvider.getApplicationContext<DetourApp>()
    private val notifications = application.getSystemService(NotificationManager::class.java)
    private val system = FakeSetupSystem()
    private val foreground = SetupService.enterForeground
    private val pair = SetupService.pairAndGrant
    private val watch = SetupService.watchPairingPort
    private val executorFactory = SetupService.executorFactory
    private val attempts = mutableListOf<Pair<Int, String>>()
    private var result = PairingResult.REFUSED
    private var watched = false
    private lateinit var onPort: (Int) -> Unit

    @Before
    fun fakes() {
        application.setup = Setup(system, PreferenceStore(application), application::showSetupEnd)
        SetupService.executorFactory = { DirectExecutor() }
        SetupService.pairAndGrant = { _, port, code ->
            attempts += port to code
            result
        }
        SetupService.watchPairingPort = { _, listener ->
            watched = true
            onPort = listener
            AutoCloseable { watched = false }
        }
    }

    @After
    fun restore() {
        SetupService.enterForeground = foreground
        SetupService.pairAndGrant = pair
        SetupService.watchPairingPort = watch
        SetupService.executorFactory = executorFactory
    }

    private fun started(): ServiceController<SetupService> {
        application.setup.start()
        return Robolectric.buildService(SetupService::class.java, Intent(application, SetupService::class.java)).create().startCommand(0, 1)
    }

    private fun atCode() = started().also {
        system.on += DebugSetting.entries
        port(40_000)
    }

    private fun port(value: Int) {
        onPort(value)
        ShadowLooper.idleMainLooper()
    }

    private fun tick() = ShadowLooper.idleMainLooper(SetupService.CHECK_MILLIS, TimeUnit.MILLISECONDS)

    private fun ServiceController<SetupService>.enter(code: String) {
        val intent = Intent(application, SetupService::class.java)
        RemoteInput.addResultsToIntent(
            arrayOf(RemoteInput.Builder(SetupService.KEY_CODE).build()),
            intent,
            Bundle().apply { putCharSequence(SetupService.KEY_CODE, code) },
        )
        get().onStartCommand(intent, 0, 2)
        ShadowLooper.idleMainLooper()
    }

    private fun ServiceController<SetupService>.notification(): Notification = shadowOf(get()).lastForegroundNotification

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun Notification.opens() = contentIntent?.let { shadowOf(it).savedIntent.action }

    private fun ended() = shadowOf(notifications).getNotification(SetupService.END_NOTIFICATION_ID)

    @Test
    fun `S8 the notification names the current step`() {
        val service = started()
        assertEquals(application.getString(R.string.setup_developer_mode), service.notification().text())
        system.on += DebugSetting.DEVELOPER_MODE
        tick()
        assertEquals(application.getString(R.string.setup_wireless_debugging), service.notification().text())
        system.on += DebugSetting.WIRELESS_DEBUGGING
        tick()
        assertEquals(application.getString(R.string.setup_pairing_window), service.notification().text())
        port(40_000)
        assertEquals(application.getString(R.string.setup_code), service.notification().text())
        port(-1)
        assertEquals(application.getString(R.string.setup_pairing_window), service.notification().text())
    }

    @Test
    fun `S8 a tap opens the settings of the step, and nothing while the window with the code is open`() {
        for (action in listOf(Settings.ACTION_DEVICE_INFO_SETTINGS, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) {
            shadowOf(application.packageManager).addResolveInfoForIntent(
                Intent(action),
                ResolveInfo().apply {
                    activityInfo = ActivityInfo().apply {
                        packageName = "com.android.settings"
                        name = action
                    }
                },
            )
        }
        val service = started()
        assertEquals(Settings.ACTION_DEVICE_INFO_SETTINGS, service.notification().opens())
        system.on += DebugSetting.DEVELOPER_MODE
        tick()
        assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, service.notification().opens())
        system.on += DebugSetting.WIRELESS_DEBUGGING
        tick()
        assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, service.notification().opens())
        port(40_000)
        assertNull(service.notification().contentIntent)
    }

    @Test
    fun `where the device has no settings of the step a tap opens its settings`() {
        assertEquals(Settings.ACTION_SETTINGS, started().notification().opens())
    }

    @Test
    fun `S8 the notification takes the code only in the last step`() {
        val service = started()
        assertNull(service.notification().actions)
        system.on += DebugSetting.entries
        port(40_000)
        val action = service.notification().actions.single()
        assertEquals(SetupService.KEY_CODE, action.remoteInputs.single().resultKey)
        port(-1)
        assertNull(service.notification().actions)
    }

    @Test
    fun `S8 the code goes to the announced port, and a refused one can be entered again`() {
        val service = atCode()
        service.enter(" 123456 ")
        assertEquals(listOf(40_000 to "123456"), attempts)
        assertTrue(service.notification().text().startsWith(application.getString(R.string.setup_code_refused)))
        assertNotNull(service.notification().actions)
        port(40_001)
        service.enter("654321")
        assertEquals(40_001 to "654321", attempts.last())
    }

    @Test
    fun `S8 with the code entered the notification says that the setup is being finished`() {
        SetupService.executorFactory = { HeldExecutor() }
        val service = atCode()
        service.enter("123456")
        assertEquals(application.getString(R.string.setup_finishing), service.notification().text())
        assertNull(service.notification().actions)
    }

    @Test
    fun `S8 the setup fails when the entered code stays without an answer`() {
        SetupService.executorFactory = { HeldExecutor() }
        val service = atCode()
        service.enter("123456")
        ShadowLooper.idleMainLooper(59, TimeUnit.SECONDS)
        assertTrue(application.setup.running)
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        assertEquals(SetupFailure.NOT_GRANTED, application.setup.failure)
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
    }

    @Test
    fun `S8 a refused code does not end the setup later`() {
        val service = atCode()
        service.enter("123456")
        ShadowLooper.idleMainLooper(2, TimeUnit.MINUTES)
        assertTrue(application.setup.running)
    }

    @Test
    fun `S8 a code that is not one is refused without an attempt`() {
        val service = atCode()
        service.enter("12345")
        assertEquals(emptyList<Any>(), attempts)
        assertTrue(service.notification().text().startsWith(application.getString(R.string.setup_code_refused)))
    }

    @Test
    fun `an ended setup shows no step again`() {
        started()
        var shown = 0
        SetupService.enterForeground = { _, _ -> shown++ }
        system.permitted = true
        tick()
        assertEquals(0, shown)
    }

    @Test
    fun `S8 the granted permission ends the setup, and a tap on the notification opens the app`() {
        val service = atCode()
        system.permitted = true
        tick()
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        assertTrue(shadowOf(service.get()).isForegroundStopped)
        assertEquals(application.getString(R.string.setup_done), ended().text())
        assertEquals(MainActivity::class.java.name, shadowOf(ended().contentIntent).savedIntent.component!!.className)
        assertEquals(emptySet<DebugSetting>(), system.on)
    }

    @Test
    fun `S8 a failed setup says so, and a tap on the notification opens the app`() {
        result = PairingResult.NOT_GRANTED
        val service = atCode()
        service.enter("123456")
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        val reason = application.getString(R.string.failure_not_granted)
        assertEquals(application.getString(R.string.setup_failed, reason), ended().text())
        assertEquals(MainActivity::class.java.name, shadowOf(ended().contentIntent).savedIntent.component!!.className)
    }

    @Test
    fun `S8 the setup fails when Wi-Fi is lost`() {
        val service = started()
        system.wifi = false
        tick()
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        assertEquals(SetupFailure.NO_WIFI, application.setup.failure)
    }

    @Test
    fun `S8 the setup fails when Android refuses to start the service`() {
        SetupService.enterForeground = { _, _ -> throw IllegalStateException("refused") }
        val service = started()
        assertTrue(shadowOf(service.get()).isStoppedBySelf)
        assertEquals(SetupFailure.STOPPED, application.setup.failure)
    }

    @Test
    fun `S8 the setup fails when Android stops the service`() {
        started().destroy()
        assertEquals(SetupFailure.STOPPED, application.setup.failure)
        assertFalse(watched)
    }

    @Test
    fun `S8 a cancelled setup leaves neither a notification nor a reason`() {
        val service = started()
        application.setup.cancel()
        tick()
        assertTrue(shadowOf(service.get()).isForegroundStopped)
        service.destroy()
        assertNull(ended())
        assertNull(application.setup.failure)
    }

    @Test
    fun `S8 a dismissed notification is shown again`() {
        val service = started()
        var shown = 0
        SetupService.enterForeground = { _, _ -> shown++ }
        val again = shadowOf(service.notification().deleteIntent)
        assertEquals(SetupService::class.java.name, again.savedIntent.component!!.className)
        service.get().onStartCommand(again.savedIntent, 0, 2)
        assertEquals(1, shown)
    }

    @Test
    fun `S8 the notification cannot show while it is turned off`() {
        val android = AndroidSetupSystem(application)
        assertTrue(android.notificationShown())
        shadowOf(notifications).setNotificationsEnabled(false)
        assertFalse(android.notificationShown())
    }

    @Test
    fun `S8 the app reads and switches off the settings of debugging`() {
        val android = AndroidSetupSystem(application)
        val keys = listOf("development_settings_enabled", "adb_enabled", "adb_wifi_enabled")
        for ((setting, key) in DebugSetting.entries.zip(keys)) {
            Settings.Global.putInt(application.contentResolver, key, 0)
            assertFalse(android.isOn(setting))
            Settings.Global.putInt(application.contentResolver, key, 1)
            assertTrue(android.isOn(setting))
            android.switchOff(setting)
            assertEquals(0, Settings.Global.getInt(application.contentResolver, key))
        }
    }

    @Test
    fun `S8 the setup sees whether the device is connected to Wi-Fi`() {
        val manager = application.getSystemService(ConnectivityManager::class.java)
        val android = AndroidSetupSystem(application)
        for ((transport, wifi) in listOf(NetworkCapabilities.TRANSPORT_CELLULAR to false, NetworkCapabilities.TRANSPORT_WIFI to true)) {
            val capabilities = ShadowNetworkCapabilities.newInstance()
            shadowOf(capabilities).addTransportType(transport)
            @Suppress("DEPRECATION")
            manager.allNetworks.forEach { shadowOf(manager).setNetworkCapabilities(it, capabilities) }
            assertEquals(wifi, android.onWifi())
        }
    }

    @Test
    fun `S8 the app may do what the setup needs`() {
        val info = application.packageManager.getPackageInfo(application.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions!!.toList()
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in requested)
        assertTrue("android.permission.ACCESS_LOCAL_NETWORK" in requested)
        assertEquals(Build.VERSION.SDK_INT < 37, AndroidSetupSystem(application).localNetworkAllowed())
    }

    @Test
    fun `the certificate of the debugging key is valid and signed by that key`() {
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val certificate = selfSigned(pair)
        certificate.checkValidity()
        certificate.verify(pair.public)
    }

    @Test
    fun `S8 the key is new in every setup and is not stored`() {
        val before = application.dataDir.walk().filter { it.isFile }.toSet()
        val keys = List(2) { DebuggingTools().use { it.privateKey } }
        assertFalse(keys[0].encoded.contentEquals(keys[1].encoded))
        assertEquals(before, application.dataDir.walk().filter { it.isFile }.toSet())
    }

    @Test
    fun `S8 every attempt connects with its own key, which is dropped when the attempt ends`() {
        val contexts = List(2) { DebuggingTools().use(::tlsContext) }
        assertNotSame(contexts[0], contexts[1])
        val kept = Class.forName(TLS).getDeclaredField("sslContext").apply { isAccessible = true }
        assertNull(kept.get(null))
    }

    private fun tlsContext(tools: DebuggingTools): Any {
        val pair = AbsAdbConnectionManager::class.java.getDeclaredMethod("getAdbKeyPair").apply { isAccessible = true }.invoke(tools)
        return Class.forName(TLS).getDeclaredMethod("getSslContext", pair.javaClass).apply { isAccessible = true }.invoke(null, pair)!!
    }

    private companion object {
        const val TLS = "io.github.muntashirakon.adb.SslUtils"
    }
}
