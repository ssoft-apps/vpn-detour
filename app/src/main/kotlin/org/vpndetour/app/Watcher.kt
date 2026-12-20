package org.vpndetour.app

class Watcher(private val router: Router, private val now: () -> Long) {
    private var lastSuccess = now()

    fun onAttempt(success: Boolean) {
        when (router.state()) {
            RoutingState.ON ->
                if (success) lastSuccess = now()
                else if (now() - lastSuccess >= TIMEOUT_MILLIS) router.fallBack()
            RoutingState.WAITING -> if (success) {
                router.recover()
                lastSuccess = now()
            }
            RoutingState.OFF, RoutingState.NOT_READY -> lastSuccess = now()
        }
    }

    companion object {
        const val TIMEOUT_MILLIS = 30_000L
    }
}
