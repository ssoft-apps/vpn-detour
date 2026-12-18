package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EndpointTest {
    @Test
    fun `S3 a host name or an IPv4 address with a port from 1 to 65535 is accepted`() {
        assertEquals(Endpoint("127.0.0.1", 1), Endpoint.parse("127.0.0.1", "1"))
        assertEquals(Endpoint("proxy.example", 65535), Endpoint.parse(" proxy.example ", " 65535 "))
        assertEquals(Endpoint("localhost", 8080), Endpoint.parse("localhost", "8080"))
    }

    @Test
    fun `S3 a value outside these is refused`() {
        assertNull(Endpoint.parse("127.0.0.1", "0"))
        assertNull(Endpoint.parse("127.0.0.1", "65536"))
        assertNull(Endpoint.parse("127.0.0.1", "port"))
        assertNull(Endpoint.parse("", "8080"))
        assertNull(Endpoint.parse("256.0.0.1", "8080"))
        assertNull(Endpoint.parse("bad host", "8080"))
        assertNull(Endpoint.parse("-bad.example", "8080"))
        assertNull(Endpoint.parse("::1", "8080"))
    }
}
