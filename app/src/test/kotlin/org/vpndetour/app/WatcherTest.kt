package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Test

class WatcherTest {
    private val proxy = FakeProxy("127.0.0.1:12334")
    private val store = FakeStore(Endpoint("127.0.0.1", 12334))
    private val router = Router(proxy, store) { true }
    private var time = 0L
    private val watcher = Watcher(router) { time }

    private fun attempts(seconds: Long, success: Boolean) {
        repeat((seconds / 5).toInt()) {
            time += WatchService.INTERVAL_MILLIS
            watcher.onAttempt(success)
        }
    }

    @Test
    fun `S5 in On no successful attempt for 30 seconds switches routing off and the state becomes Waiting`() {
        attempts(25, false)
        assertEquals(RoutingState.ON, router.state())
        attempts(5, false)
        assertEquals(RoutingState.WAITING, router.state())
        assertEquals(Router.PROXY_OFF, proxy.value)
    }

    @Test
    fun `S5 in On a successful attempt within 30 seconds keeps routing on`() {
        attempts(25, false)
        attempts(5, true)
        attempts(25, false)
        assertEquals(RoutingState.ON, router.state())
        assertEquals("127.0.0.1:12334", proxy.value)
    }

    @Test
    fun `S5 in Waiting the first successful attempt switches routing on and the state becomes On`() {
        attempts(30, false)
        attempts(5, false)
        assertEquals(RoutingState.WAITING, router.state())
        attempts(5, true)
        assertEquals(RoutingState.ON, router.state())
        assertEquals("127.0.0.1:12334", proxy.value)
    }
}
