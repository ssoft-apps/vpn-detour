package org.vpndetour.app

interface SystemProxy {
    fun read(): String?
    fun write(value: String)
}

interface StateStore {
    var endpoint: Endpoint?
    var waiting: Boolean
    var refused: Boolean
}

class Router(
    private val proxy: SystemProxy,
    private val store: StateStore,
    private val permitted: () -> Boolean,
) {
    fun state(): RoutingState {
        val endpoint = store.endpoint
        return when {
            !permitted() || endpoint == null -> RoutingState.NOT_READY
            proxy.read() == endpoint.proxyValue -> RoutingState.ON
            store.waiting -> RoutingState.WAITING
            else -> RoutingState.OFF
        }
    }

    fun toggle(): RoutingState {
        when (state()) {
            RoutingState.ON, RoutingState.WAITING -> switchOff()
            RoutingState.OFF -> switchOn()
            RoutingState.NOT_READY -> Unit
        }
        return state()
    }

    fun save(host: String, port: String): Boolean {
        val endpoint = Endpoint.parse(host, port) ?: return false
        val wasOn = state() == RoutingState.ON
        store.endpoint = endpoint
        if (wasOn) proxy.write(endpoint.proxyValue)
        return true
    }

    fun fallBack() {
        if (state() != RoutingState.ON) return
        store.waiting = true
        proxy.write(PROXY_OFF)
    }

    fun giveUp() {
        if (!state().isWatched()) return
        switchOff()
        store.refused = true
    }

    fun refused() = store.refused && state() == RoutingState.OFF

    fun recover() {
        if (state() == RoutingState.WAITING) switchOn()
    }

    private fun switchOn() {
        val endpoint = store.endpoint ?: return
        store.waiting = false
        store.refused = false
        proxy.write(endpoint.proxyValue)
    }

    private fun switchOff() {
        store.waiting = false
        store.refused = false
        proxy.write(PROXY_OFF)
    }

    companion object {
        const val PROXY_OFF = ":0"
    }
}
