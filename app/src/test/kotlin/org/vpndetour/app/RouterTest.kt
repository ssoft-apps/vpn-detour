package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterTest {
    private val endpoint = Endpoint("127.0.0.1", 12334)
    private val proxy = FakeProxy()
    private val store = FakeStore(endpoint)
    private var permitted = true
    private val router = Router(proxy, store) { permitted }

    @Test
    fun `S1 without the permission the state is Not ready`() {
        permitted = false
        assertEquals(RoutingState.NOT_READY, router.state())
    }

    @Test
    fun `S1 without an address and port the state is Not ready`() {
        store.endpoint = null
        assertEquals(RoutingState.NOT_READY, router.state())
    }

    @Test
    fun `S1 a proxy other than the set one is Off`() {
        proxy.value = "10.0.0.1:8080"
        assertEquals(RoutingState.OFF, router.state())
    }

    @Test
    fun `S1 the set proxy is On, also when set outside the app`() {
        proxy.value = "127.0.0.1:12334"
        assertEquals(RoutingState.ON, router.state())
    }

    @Test
    fun `S1 switched off for the VPN client is Waiting`() {
        store.waiting = true
        assertEquals(RoutingState.WAITING, router.state())
    }

    @Test
    fun `S1 after a restart the state is the one before it`() {
        router.toggle()
        val restarted = Router(proxy, store) { permitted }
        assertEquals(RoutingState.ON, restarted.state())
        proxy.value = Router.PROXY_OFF
        store.waiting = true
        assertEquals(RoutingState.WAITING, Router(proxy, store) { permitted }.state())
    }

    @Test
    fun `S2 switching on sets the proxy to the set address and port`() {
        assertEquals(RoutingState.ON, router.toggle())
        assertEquals("127.0.0.1:12334", proxy.value)
    }

    @Test
    fun `S2 switching off clears the proxy`() {
        proxy.value = "127.0.0.1:12334"
        assertEquals(RoutingState.OFF, router.toggle())
        assertEquals(Router.PROXY_OFF, proxy.value)
    }

    @Test
    fun `S2 switching turns Waiting to Off`() {
        store.waiting = true
        assertEquals(RoutingState.OFF, router.toggle())
        assertFalse(store.waiting)
    }

    @Test
    fun `S2 switching is not possible in Not ready`() {
        permitted = false
        assertEquals(RoutingState.NOT_READY, router.toggle())
        assertEquals(null, proxy.value)
    }

    @Test
    fun `S3 a valid address and port are saved`() {
        assertTrue(router.save("proxy.example", "8080"))
        assertEquals(Endpoint("proxy.example", 8080), store.endpoint)
    }

    @Test
    fun `S3 an invalid address or port is refused and the saved one stays`() {
        assertFalse(router.save("bad host", "8080"))
        assertFalse(router.save("127.0.0.1", "70000"))
        assertEquals(endpoint, store.endpoint)
    }

    @Test
    fun `S3 a changed address and port take effect at once in On`() {
        proxy.value = "127.0.0.1:12334"
        router.save("127.0.0.1", "7890")
        assertEquals("127.0.0.1:7890", proxy.value)
    }

    @Test
    fun `S3 a changed address and port do not switch routing on in Off`() {
        router.save("127.0.0.1", "7890")
        assertEquals(null, proxy.value)
    }

    @Test
    fun `S5 when Android refuses the watching in On, routing goes off and the screen is told why`() {
        router.toggle()
        router.giveUp()
        assertEquals(RoutingState.OFF, router.state())
        assertEquals(Router.PROXY_OFF, proxy.value)
        assertTrue(router.refused())
    }

    @Test
    fun `S5 when Android refuses the watching in Waiting, the state becomes Off and the screen is told why`() {
        store.waiting = true
        router.giveUp()
        assertEquals(RoutingState.OFF, router.state())
        assertTrue(router.refused())
    }

    @Test
    fun `S5 switching routing on ends the message of a refusal`() {
        router.toggle()
        router.giveUp()
        router.toggle()
        proxy.value = Router.PROXY_OFF
        assertFalse(router.refused())
    }
}
