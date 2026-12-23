package org.vpndetour.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings

class PreferenceStore(context: Context) : StateStore, PanelStore, SetupStore {
    private val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun follow(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.registerOnSharedPreferenceChangeListener(listener)

    fun unfollow(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        preferences.unregisterOnSharedPreferenceChangeListener(listener)

    override var endpoint: Endpoint?
        get() {
            val host = preferences.getString(KEY_HOST, null) ?: return null
            return Endpoint(host, preferences.getInt(KEY_PORT, 0))
        }
        set(value) {
            preferences.edit().apply {
                if (value == null) remove(KEY_HOST).remove(KEY_PORT)
                else putString(KEY_HOST, value.host).putInt(KEY_PORT, value.port)
            }.apply()
        }

    override var waiting: Boolean
        get() = preferences.getBoolean(KEY_WAITING, false)
        set(value) = preferences.edit().putBoolean(KEY_WAITING, value).apply()

    override var refused: Boolean
        get() = preferences.getBoolean(KEY_REFUSED, false)
        set(value) = preferences.edit().putBoolean(KEY_REFUSED, value).apply()

    var ownProxy: String?
        get() = preferences.getString(KEY_OWN_PROXY, null)
        set(value) = preferences.edit().putString(KEY_OWN_PROXY, value).apply()

    var ownBoot: Int
        get() = preferences.getInt(KEY_OWN_BOOT, 0)
        set(value) = preferences.edit().putInt(KEY_OWN_BOOT, value).apply()

    var notificationsAsked: Boolean
        get() = preferences.getBoolean(KEY_NOTIFICATIONS_ASKED, false)
        set(value) = preferences.edit().putBoolean(KEY_NOTIFICATIONS_ASKED, value).apply()

    override var panelOn: Boolean
        get() = preferences.getBoolean(KEY_PANEL_ON, false)
        set(value) = preferences.edit().putBoolean(KEY_PANEL_ON, value).apply()

    override var addingWaits: Boolean
        get() = preferences.getBoolean(KEY_ADDING_WAITS, false)
        set(value) = preferences.edit().putBoolean(KEY_ADDING_WAITS, value).apply()

    var offerAnswered: Boolean
        get() = preferences.getBoolean(KEY_OFFER_ANSWERED, false)
        set(value) = preferences.edit().putBoolean(KEY_OFFER_ANSWERED, value).apply()

    override var offBefore: Set<DebugSetting>
        get() = preferences.getStringSet(KEY_OFF_BEFORE, null).orEmpty().map(DebugSetting::valueOf).toSet()
        set(value) = preferences.edit().putStringSet(KEY_OFF_BEFORE, value.map { it.name }.toSet()).apply()

    override var setupFailure: SetupFailure?
        get() = preferences.getString(KEY_SETUP_FAILURE, null)?.let(SetupFailure::valueOf)
        set(value) = preferences.edit().putString(KEY_SETUP_FAILURE, value?.name).apply()

    private companion object {
        const val FILE = "routing"
        const val KEY_OFF_BEFORE = "off_before"
        const val KEY_SETUP_FAILURE = "setup_failure"
        const val KEY_PANEL_ON = "panel_on"
        const val KEY_ADDING_WAITS = "adding_waits"
        const val KEY_OFFER_ANSWERED = "offer_answered"
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_WAITING = "waiting"
        const val KEY_REFUSED = "refused"
        const val KEY_OWN_PROXY = "own_proxy"
        const val KEY_OWN_BOOT = "own_boot"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
    }
}

fun Context.hasSecureSettingsPermission() = isGranted(Manifest.permission.WRITE_SECURE_SETTINGS)

fun Context.router(): Router {
    val store = PreferenceStore(this)
    return Router(GlobalProxy(this, store), store) { hasSecureSettingsPermission() }
}

class AndroidPanelSystem(private val context: Context) : PanelSystem {
    private val control = ComponentName(context, PanelControl::class.java)

    override val sdk: Int get() = Build.VERSION.SDK_INT

    override fun permitted() = context.hasSecureSettingsPermission()

    override fun setControlEnabled(enabled: Boolean) {
        val state = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        context.packageManager.setComponentEnabledSetting(control, state, PackageManager.DONT_KILL_APP)
    }

    override fun readTiles(): Result<String?> =
        try {
            Result.success(Settings.Secure.getString(context.contentResolver, TILES))
        } catch (e: SecurityException) {
            Result.failure(e)
        }

    override fun writeTiles(value: String) =
        try {
            Settings.Secure.putString(context.contentResolver, TILES, value)
        } catch (e: SecurityException) {
            false
        }

    @SuppressLint("DiscouragedApi")
    override fun defaultTiles(): String? =
        try {
            val resources = context.packageManager.getResourcesForApplication(SYSTEM_UI)
            val id = resources.getIdentifier("quick_settings_tiles_default", "string", SYSTEM_UI)
            if (id == 0) null else resources.getString(id)
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }

    override fun requestAdd(done: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return done(false)
        context.getSystemService(StatusBarManager::class.java).requestAddTileService(
            control,
            context.getString(R.string.app_name),
            Icon.createWithResource(context, R.drawable.ic_tile),
            context.mainExecutor,
        ) { result -> done(isAdded(result)) }
    }

    private companion object {
        const val TILES = "sysui_qs_tiles"
        const val SYSTEM_UI = "com.android.systemui"
    }
}

internal fun isAdded(requestResult: Int) =
    requestResult == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ||
        requestResult == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED

class AndroidSetupSystem(private val context: Context) : SetupSystem {
    override fun permitted() = context.hasSecureSettingsPermission()

    @Suppress("DEPRECATION")
    override fun onWifi(): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java)
        return manager.allNetworks.any { manager.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
    }

    override fun localNetworkAllowed() = Build.VERSION.SDK_INT < 37 || context.isGranted(Manifest.permission.ACCESS_LOCAL_NETWORK)

    override fun notificationShown() = context.channelShown(SetupService.CHANNEL_SETUP)

    override fun isOn(setting: DebugSetting) = Settings.Global.getInt(context.contentResolver, setting.key, 0) != 0

    override fun switchOff(setting: DebugSetting) {
        Settings.Global.putInt(context.contentResolver, setting.key, 0)
    }

    private val DebugSetting.key
        get() = when (this) {
            DebugSetting.DEVELOPER_MODE -> Settings.Global.DEVELOPMENT_SETTINGS_ENABLED
            DebugSetting.USB_DEBUGGING -> Settings.Global.ADB_ENABLED
            DebugSetting.WIRELESS_DEBUGGING -> "adb_wifi_enabled"
        }
}

fun Context.panelSetting() = (applicationContext as DetourApp).panelSetting
