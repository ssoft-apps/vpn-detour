package org.vpndetour.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class WatchService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var executor: ExecutorService
    private lateinit var router: Router
    private lateinit var watcher: Watcher
    private var destroyed = false
    private var attemptRuns = false
    private var shown: Any? = null
    private var notification: Notification? = null
    private val tick = Runnable { attempt() }

    override fun onBind(intent: Intent?) = null

    override fun onCreate() {
        super.onCreate()
        running = true
        executor = executorFactory()
        router = router()
        watcher = Watcher(router) { SystemClock.elapsedRealtime() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        shown = null
        if (show()) {
            handler.removeCallbacks(tick)
            handler.postDelayed(tick, INTERVAL_MILLIS)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        destroyed = true
        running = false
        handler.removeCallbacks(tick)
        executor.shutdownNow()
        super.onDestroy()
    }

    private fun attempt() {
        if (destroyed) return
        handler.postDelayed(tick, INTERVAL_MILLIS)
        if (attemptRuns) return
        val endpoint = PreferenceStore(this).endpoint
        if (endpoint == null) {
            show()
            return
        }
        attemptRuns = true
        executor.execute {
            val success = probe(endpoint)
            handler.post {
                attemptRuns = false
                if (!destroyed) {
                    watcher.onAttempt(success)
                    show()
                }
            }
        }
    }

    private fun show(): Boolean {
        val state = router.state()
        val key = listOf(state, PreferenceStore(this).endpoint)
        if (key != shown) {
            shown = key
            val posted = if (state.isWatched()) stateNotification(this, state) else notification ?: stateNotification(this, state)
            notification = posted
            try {
                enterForeground(this, posted)
            } catch (e: IllegalStateException) {
                // Android refuses a start from the background where it grants no exemption.
                router.giveUp()
                handler.removeCallbacks(tick)
                stopSelf()
                return false
            }
        }
        if (state.isWatched()) return true
        handler.removeCallbacks(tick)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return false
    }

    companion object {
        const val NOTIFICATION_ID = 1
        const val CHANNEL_STATE = "state"
        const val INTERVAL_MILLIS = 5_000L
        const val ATTEMPT_MILLIS = 3_000

        @Volatile
        internal var running = false
        internal var probe: (Endpoint) -> Boolean = ::reachable
        internal var executorFactory: () -> ExecutorService = { Executors.newSingleThreadExecutor() }
        internal var enterForeground: (Service, Notification) -> Unit = { service, notification ->
            service.enterForeground(NOTIFICATION_ID, notification)
        }
    }
}

internal fun Service.enterForeground(id: Int, notification: Notification) =
    if (Build.VERSION.SDK_INT >= 34) {
        startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
    } else {
        startForeground(id, notification)
    }

internal fun reachable(endpoint: Endpoint) =
    try {
        Socket().use { it.connect(InetSocketAddress(endpoint.host, endpoint.port), WatchService.ATTEMPT_MILLIS) }
        true
    } catch (e: IOException) {
        false
    } catch (e: IllegalArgumentException) {
        false
    }

fun RoutingState.isWatched() = this == RoutingState.ON || this == RoutingState.WAITING

fun Context.stateNotificationShown() = channelShown(WatchService.CHANNEL_STATE)

fun Context.channelShown(id: String): Boolean {
    val manager = getSystemService(NotificationManager::class.java)
    val channel = manager.getNotificationChannel(id)
    return manager.areNotificationsEnabled() && channel?.importance != NotificationManager.IMPORTANCE_NONE
}

fun Context.openStateNotificationSettings() = startActivity(
    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, WatchService.CHANNEL_STATE),
)

fun createChannels(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(
        NotificationChannel(WatchService.CHANNEL_STATE, context.getString(R.string.channel_state), NotificationManager.IMPORTANCE_DEFAULT).apply {
            setSound(null, null)
            enableVibration(false)
        },
    )
}

fun stateNotification(context: Context, state: RoutingState): Notification {
    val endpoint = PreferenceStore(context).endpoint
    val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val again = PendingIntent.getService(context, 1, Intent(context, WatchService::class.java), PendingIntent.FLAG_IMMUTABLE)
    val builder = Notification.Builder(context, WatchService.CHANNEL_STATE)
        .setOngoing(true)
        .setContentIntent(open)
        .setDeleteIntent(again)
    if (Build.VERSION.SDK_INT >= 31) builder.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
    return if (state == RoutingState.WAITING) {
        builder.setSmallIcon(R.drawable.ic_waiting).setContentTitle(context.getString(R.string.notification_waiting)).build()
    } else if (state != RoutingState.ON) {
        builder.setSmallIcon(R.drawable.ic_tile).setContentTitle(context.getString(R.string.notification_off)).build()
    } else {
        builder.setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(context.getString(R.string.notification_on))
            .setContentText(endpoint?.let { "${it.host}:${it.port}" })
            .build()
    }
}

fun Context.syncWatch() {
    if (!router().state().isWatched() && !WatchService.running) return
    try {
        startForegroundService(Intent(this, WatchService::class.java))
    } catch (e: IllegalStateException) {
        // Android refuses a start from the background where it grants no exemption.
        router().giveUp()
    }
}
