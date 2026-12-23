package org.vpndetour.app

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 31, 32, 33, 34, 35, 36, 37])
class RelayTest {
    private fun server() = ServerSocket(0, 1, InetAddress.getByName(THIS_DEVICE)).apply { soTimeout = LIMIT_MILLIS }

    private fun ServerSocket.guest() = accept().apply { soTimeout = LIMIT_MILLIS }

    @Test
    fun `S8 an attempt without an answer ends with the setup and leaves no key`() {
        server().use { silent ->
            val executor = Executors.newSingleThreadExecutor()
            executor.execute { pairAndGrant(ApplicationProvider.getApplicationContext(), silent.localPort, "123456") }
            silent.guest().use { connection ->
                assertTrue(connection.getInputStream().read() >= 0)
                executor.shutdownNow()
                assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
            }
        }
        assertNull(Class.forName("io.github.muntashirakon.adb.SslUtils").getDeclaredField("sslContext").apply { isAccessible = true }.get(null))
    }

    @Test
    fun `S8 a challenge sent before TLS is not signed`() {
        server().use { tools ->
            val answer = CompletableFuture<String>()
            thread {
                tools.guest().use {
                    it.getOutputStream().write(challenge())
                    val received = ByteArrayOutputStream()
                    try {
                        it.getInputStream().copyTo(received)
                    } catch (e: IOException) {
                        // The relay may drop the connection before it has read the whole challenge.
                    }
                    answer.complete(received.toString("ISO-8859-1"))
                }
            }
            DebuggingTools().use { assertFalse(runThroughAny(it, LinkedBlockingQueue(listOf(tools.localPort)), "", 1_000) { false }) }
            assertFalse("AUTH" in answer.get(5, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `an answer that begins as expected passes whole, and so does what is sent`() {
        server().use { tools ->
            Relay(tools.localPort, "STLS".toByteArray()).use { relay ->
                Socket(THIS_DEVICE, relay.port).apply { soTimeout = LIMIT_MILLIS }.use { near ->
                    tools.guest().use { far ->
                        near.getOutputStream().write("hello".toByteArray())
                        assertEquals("hello", far.receive(5))
                        far.getOutputStream().write("STLS and more".toByteArray())
                        assertEquals("STLS and more", near.receive(13))
                    }
                }
            }
        }
    }

    @Test
    fun `S8 another app neither frees the port of the relay nor keeps it busy`() {
        server().use { tools ->
            Relay(tools.localPort).use { relay ->
                Socket(THIS_DEVICE, relay.port).close()
                tools.guest().use { assertEquals(-1, it.getInputStream().read()) }
                Socket(THIS_DEVICE, relay.port).use {
                    tools.guest().use {
                        Socket(THIS_DEVICE, relay.port).apply { soTimeout = LIMIT_MILLIS }.use { near ->
                            tools.guest().use { far ->
                                near.getOutputStream().write("hello".toByteArray())
                                assertEquals("hello", far.receive(5))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun Socket.receive(size: Int) = String(ByteArray(size).also(DataInputStream(getInputStream())::readFully))

    private fun challenge(): ByteArray {
        val token = ByteArray(20) { 1 }
        return ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(AUTH).putInt(1).putInt(0).putInt(token.size).putInt(token.sum()).putInt(AUTH.inv()).put(token)
        }.array()
    }

    private companion object {
        const val AUTH = 0x48545541
        const val LIMIT_MILLIS = 5_000
    }
}
