package org.vpndetour.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

class GlobalProxy(private val context: Context) : SystemProxy {
    override fun read(): String? = Settings.Global.getString(context.contentResolver, Settings.Global.HTTP_PROXY)

    override fun write(value: String) {
        Settings.Global.putString(context.contentResolver, Settings.Global.HTTP_PROXY, value)
    }
}

class PreferenceStore(context: Context) : StateStore {
    private val preferences = context.getSharedPreferences("routing", Context.MODE_PRIVATE)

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

    var notificationsAsked: Boolean
        get() = preferences.getBoolean(KEY_NOTIFICATIONS_ASKED, false)
        set(value) = preferences.edit().putBoolean(KEY_NOTIFICATIONS_ASKED, value).apply()

    private companion object {
        const val KEY_HOST = "host"
        const val KEY_PORT = "port"
        const val KEY_WAITING = "waiting"
        const val KEY_NOTIFICATIONS_ASKED = "notifications_asked"
    }
}

fun Context.hasSecureSettingsPermission() =
    checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

fun Context.router() = Router(GlobalProxy(this), PreferenceStore(this)) { hasSecureSettingsPermission() }
