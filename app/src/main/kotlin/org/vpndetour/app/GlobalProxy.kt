package org.vpndetour.app

import android.content.Context
import android.net.ConnectivityManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

class GlobalProxy(private val context: Context, private val store: PreferenceStore) : SystemProxy {
    private val resolver = context.contentResolver

    override fun read(): String? {
        val stored = stored()
        if (stored != null) return stored
        return store.ownProxy?.takeIf { store.ownBoot == boot() && it == effective(context) }
    }

    override fun write(value: String) {
        if (value == Router.PROXY_OFF) {
            store.ownProxy = null
        } else {
            store.ownProxy = value
            store.ownBoot = boot()
        }
        Settings.Global.putString(resolver, Settings.Global.HTTP_PROXY, value)
        if (value != Router.PROXY_OFF) eraseOnceApplied(value, ATTEMPTS)
    }

    fun onProcessStart() {
        val stored = stored()
        val own = store.ownProxy
        when {
            stored == null -> if (own != null && store.ownBoot != boot()) write(own)
            stored == store.endpoint?.proxyValue -> write(stored)
            else -> store.ownProxy = null
        }
    }

    private fun stored() = Settings.Global.getString(resolver, Settings.Global.HTTP_PROXY)?.ifEmpty { null }

    private fun recorded() =
        Settings.Global.getString(resolver, RECORDED_HOST) + ":" + Settings.Global.getString(resolver, RECORDED_PORT)

    private fun boot() = Settings.Global.getInt(resolver, Settings.Global.BOOT_COUNT, 0)

    private fun eraseOnceApplied(value: String, attempts: Int) {
        if (stored() != value) return
        // Android does not write its record again for a proxy it already holds.
        if (recorded() == value || attempts == 0 && effective(context) == value) return erase()
        if (attempts > 0) handler.postDelayed({ eraseOnceApplied(value, attempts - 1) }, ATTEMPT_MILLIS)
    }

    private fun erase() {
        Settings.Global.putString(resolver, RECORDED_HOST, "")
        Settings.Global.putString(resolver, RECORDED_PORT, "0")
        Settings.Global.putString(resolver, Settings.Global.HTTP_PROXY, "")
    }

    companion object {
        // Android writes these two when it applies the proxy and reads them when it starts.
        private const val RECORDED_HOST = "global_http_proxy_host"
        private const val RECORDED_PORT = "global_http_proxy_port"
        private const val ATTEMPT_MILLIS = 100L
        private const val ATTEMPTS = 100
        private val handler = Handler(Looper.getMainLooper())

        internal var effective: (Context) -> String? = ::effectiveProxy
    }
}

internal fun effectiveProxy(context: Context) =
    context.getSystemService(ConnectivityManager::class.java).defaultProxy?.let { "${it.host}:${it.port}" }
