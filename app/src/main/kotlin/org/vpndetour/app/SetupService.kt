package org.vpndetour.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import io.github.muntashirakon.adb.android.AdbMdns
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class SetupService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var executor: ExecutorService
    private lateinit var setup: Setup
    private var watch: AutoCloseable? = null
    private var port = 0
    private var shown: Any? = null
    private var inForeground = false
    private var destroyed = false
    private val deadline = Runnable {
        setup.fail(SetupFailure.NOT_GRANTED)
        show()
    }
    private val tick = object : Runnable {
        override fun run() {
            setup.check()
            if (show()) handler.postDelayed(this, CHECK_MILLIS)
        }
    }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        executor = executorFactory()
        setup = setup()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val code = intent?.let(RemoteInput::getResultsFromIntent)?.getCharSequence(KEY_CODE)?.let { setup.takeCode(it.toString()) }
        if (code != null) attempt(port, code)
        shown = null
        if (show()) {
            if (watch == null) watch = watchPairingPort(this, ::onPort)
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, CHECK_MILLIS)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacks(tick)
        handler.removeCallbacks(deadline)
        watch?.close()
        executor.shutdownNow()
        setup.fail(SetupFailure.STOPPED)
        super.onDestroy()
    }

    private fun onPort(found: Int) {
        handler.post {
            if (destroyed) return@post
            port = found
            setup.windowOpen = found > 0
            show()
        }
    }

    private fun attempt(port: Int, code: String) {
        handler.postDelayed(deadline, ATTEMPT_MILLIS)
        executor.execute {
            val result = pairAndGrant(applicationContext, port, code)
            handler.post {
                if (destroyed) return@post
                handler.removeCallbacks(deadline)
                setup.onAttempt(result)
                show()
            }
        }
    }

    private fun show(): Boolean {
        val key = listOf(setup.running, setup.step(), setup.codeRefused)
        // Android ends the app when a started service never enters the foreground, even if the setup has ended.
        if (key != shown && (setup.running || !inForeground)) {
            shown = key
            inForeground = true
            try {
                enterForeground(this, stepNotification(this, setup.step(), setup.codeRefused))
            } catch (e: IllegalStateException) {
                setup.fail(SetupFailure.STOPPED)
            }
        }
        if (setup.running) return true
        handler.removeCallbacks(tick)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return false
    }

    companion object {
        const val NOTIFICATION_ID = 2
        const val END_NOTIFICATION_ID = 3
        const val CHANNEL_SETUP = "setup"
        const val KEY_CODE = "code"
        const val CHECK_MILLIS = 1_000L
        const val ATTEMPT_MILLIS = 60_000L

        internal var executorFactory: () -> ExecutorService = { Executors.newSingleThreadExecutor() }
        internal var enterForeground: (Service, Notification) -> Unit = { service, notification ->
            service.enterForeground(NOTIFICATION_ID, notification)
        }
        internal var pairAndGrant: (Context, Int, String) -> PairingResult = ::pairAndGrant
        internal var watchPairingPort: (Context, (Int) -> Unit) -> AutoCloseable = { context, onPort ->
            val watch = AdbMdns(context, AdbMdns.SERVICE_TYPE_TLS_PAIRING) { _, port -> onPort(port) }
            watch.start()
            AutoCloseable(watch::stop)
        }
    }
}

fun Context.setup() = (applicationContext as DetourApp).setup

fun Context.isGranted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

fun setupPossible() = Build.VERSION.SDK_INT >= 30

fun Context.missingSetupPermissions() = buildList {
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    if (Build.VERSION.SDK_INT >= 37) add(Manifest.permission.ACCESS_LOCAL_NETWORK)
}.filterNot { isGranted(it) }

fun createSetupChannel(context: Context) {
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(
        NotificationChannel(SetupService.CHANNEL_SETUP, context.getString(R.string.channel_setup), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
        },
    )
}

/** Null in the steps that open nothing. */
fun Context.stepSettings(step: SetupStep): Intent? {
    val action = when (step) {
        SetupStep.DEVELOPER_MODE -> Settings.ACTION_DEVICE_INFO_SETTINGS
        SetupStep.WIRELESS_DEBUGGING, SetupStep.PAIRING_WINDOW -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        SetupStep.CODE, SetupStep.FINISHING -> return null
    }
    val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return if (intent.resolveActivity(packageManager) != null) intent else Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}

fun stepNotification(context: Context, step: SetupStep, codeRefused: Boolean): Notification {
    val hint = context.getString(
        when (step) {
            SetupStep.DEVELOPER_MODE -> R.string.setup_developer_mode
            SetupStep.WIRELESS_DEBUGGING -> R.string.setup_wireless_debugging
            SetupStep.PAIRING_WINDOW -> R.string.setup_pairing_window
            SetupStep.CODE -> R.string.setup_code
            SetupStep.FINISHING -> R.string.setup_finishing
        },
    )
    val text = if (codeRefused) "${context.getString(R.string.setup_code_refused)} $hint" else hint
    val service = Intent(context, SetupService::class.java)
    val builder = Notification.Builder(context, SetupService.CHANNEL_SETUP)
        .setSmallIcon(R.drawable.ic_tile)
        .setContentTitle(context.getString(R.string.setup_title))
        .setContentText(text)
        .setStyle(Notification.BigTextStyle().bigText(text))
        .setOngoing(true)
        .setDeleteIntent(PendingIntent.getService(context, 0, service, PendingIntent.FLAG_IMMUTABLE))
    if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
    context.stepSettings(step)?.let {
        builder.setContentIntent(PendingIntent.getActivity(context, step.ordinal, it, PendingIntent.FLAG_IMMUTABLE))
    }
    if (step == SetupStep.CODE) {
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val reply = PendingIntent.getService(context, 1, service, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        builder.addAction(
            Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_tile), context.getString(R.string.setup_enter_code), reply)
                .addRemoteInput(RemoteInput.Builder(SetupService.KEY_CODE).setLabel(context.getString(R.string.setup_code_label)).build())
                .build(),
        )
    }
    return builder.build()
}

fun Context.showSetupEnd(failure: SetupFailure?) {
    val text = if (failure == null) getString(R.string.setup_done) else getString(R.string.setup_failed, getString(failure.text))
    val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    getSystemService(NotificationManager::class.java).notify(
        SetupService.END_NOTIFICATION_ID,
        Notification.Builder(this, SetupService.CHANNEL_SETUP)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(getString(R.string.setup_title))
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build(),
    )
}

val SetupFailure.text
    get() = when (this) {
        SetupFailure.NO_WIFI -> R.string.failure_no_wifi
        SetupFailure.NO_LOCAL_NETWORK -> R.string.failure_no_local_network
        SetupFailure.NO_NOTIFICATION -> R.string.failure_no_notification
        SetupFailure.STOPPED -> R.string.failure_stopped
        SetupFailure.NOT_GRANTED -> R.string.failure_not_granted
    }

val DebugSetting.text
    get() = when (this) {
        DebugSetting.DEVELOPER_MODE -> R.string.setting_developer_mode
        DebugSetting.USB_DEBUGGING -> R.string.setting_usb_debugging
        DebugSetting.WIRELESS_DEBUGGING -> R.string.setting_wireless_debugging
    }
