package org.vpndetour.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings

class GlobalProxy(private val context: Context) : SystemProxy {
    override fun read(): String? = Settings.Global.getString(context.contentResolver, Settings.Global.HTTP_PROXY)

    override fun write(value: String) {
        Settings.Global.putString(context.contentResolver, Settings.Global.HTTP_PROXY, value)
    }
}

class PreferenceStore(context: Context) : StateStore, PanelStore {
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

    private companion object {
        const val FILE = "routing"
        const val KEY_PANEL_ON = "panel_on"
        const val KEY_ADDING_WAITS = "adding_waits"
        const val KEY_OFFER_ANSWERED = "offer_answered"
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_WAITING = "waiting"
        const val KEY_REFUSED = "refused"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
    }
}

fun Context.hasSecureSettingsPermission() =
    checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

fun Context.router() = Router(GlobalProxy(this), PreferenceStore(this)) { hasSecureSettingsPermission() }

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

fun Context.panelSetting() = (applicationContext as DetourApp).panelSetting
