package org.vpndetour.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30, 31, 32, 33, 34, 35, 36, 37])
class FalsePortTest {
    private val commands = CopyOnWriteArrayList<String>()
    private val live = Tools { message ->
        if (message.command == OPEN) commands += message.text
    }

    private fun assertCommandArrivesBeside(other: Tools) {
        val crashes = CopyOnWriteArrayList<Throwable>()
        val before = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, error -> crashes += error }
        try {
            other.use {
                live.use {
                    DebuggingTools().use { tools ->
                        val ports = LinkedBlockingQueue(listOf(other.port))
                        val done = {
                            if (other.connected && ports.isEmpty() && commands.isEmpty()) ports += live.port
                            commands.isNotEmpty()
                        }
                        assertTrue(runThroughAny(tools, ports, COMMAND, LIMIT_MILLIS, done))
                    }
                }
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before)
        }
        assertEquals(COMMAND, commands.first())
        assertEquals(emptyList<Throwable>(), crashes)
    }

    @Test
    fun `S8 the setup goes on through the live port when another one closes the connection`() =
        assertCommandArrivesBeside(Tools { throw IOException("closed") })

    @Test
    fun `S8 the setup goes on through the live port when another one stays silent`() = assertCommandArrivesBeside(Tools {})

    @Test
    fun `S8 the app survives another port that names a very large message size`() =
        assertCommandArrivesBeside(Tools(maxData = Int.MAX_VALUE, afterwards = header(WRITE, 0, 0, Int.MAX_VALUE)) {})

    @Test
    fun `S8 a port that names a larger message size than the app offers gets no command`() {
        val received = CopyOnWriteArrayList<String>()
        assertCommandArrivesBeside(Tools(maxData = 2 * 1024 * 1024) { received += it.text })
        assertEquals(emptyList<String>(), received)
    }

    @Test
    fun `S8 cancelling ends the talk with a silent port`() {
        Tools {}.use { silent ->
            DebuggingTools().use { tools ->
                val attempt = thread {
                    try {
                        runThroughAny(tools, LinkedBlockingQueue(listOf(silent.port)), COMMAND, LIMIT_MILLIS) { false }
                    } catch (e: InterruptedException) {
                        // Cancelled.
                    }
                }
                while (!silent.connected && attempt.isAlive) Thread.sleep(10)
                attempt.interrupt()
                attempt.join(LIMIT_MILLIS / 2)
                assertFalse(attempt.isAlive)
            }
        }
    }

    private class Message(val command: Int, val text: String)

    /** The side of the debugging tools up to the established connection. */
    private class Tools(
        private val maxData: Int = 4096,
        private val afterwards: ByteArray = byteArrayOf(),
        private val onMessage: (Message) -> Unit,
    ) : Closeable {
        private val server = ServerSocket(0, 0, InetAddress.getByName(THIS_DEVICE))

        @Volatile
        var connected = false
        val port get() = server.localPort

        init {
            thread {
                try {
                    while (true) server.accept().use(::serve)
                } catch (e: IOException) {
                    // The test has ended.
                }
            }
        }

        private fun serve(plain: Socket) = try {
            read(plain.getInputStream())
            plain.getOutputStream().write(header(STLS, 0x01000000, 0, 0))
            read(plain.getInputStream())
            val secure = context.socketFactory.createSocket(plain, null, plain.port, false) as SSLSocket
            secure.useClientMode = false
            secure.outputStream.write(header(CONNECT, 0x01000001, maxData, 0) + afterwards)
            connected = true
            while (true) onMessage(read(secure.inputStream))
        } catch (e: IOException) {
            // The app has closed the connection, or this side does.
        }

        override fun close() = server.close()
    }

    private companion object {
        const val COMMAND = "shell:grant"
        const val LIMIT_MILLIS = 10_000L
        const val CONNECT = 0x4e584e43
        const val STLS = 0x534c5453
        const val OPEN = 0x4e45504f
        const val WRITE = 0x45545257

        val context: SSLContext by lazy {
            val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
            val store = KeyStore.getInstance(KeyStore.getDefaultType()).apply {
                load(null, null)
                setKeyEntry("tools", pair.private, charArrayOf(), arrayOf(selfSigned(pair)))
            }
            val keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply { init(store, charArrayOf()) }
            SSLContext.getInstance("TLS").apply { init(keys.keyManagers, null, null) }
        }

        fun header(command: Int, first: Int, second: Int, size: Int): ByteArray = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(command).putInt(first).putInt(second).putInt(size).putInt(0).putInt(command.inv()).array()

        fun read(input: InputStream): Message {
            val data = DataInputStream(input)
            val header = ByteBuffer.wrap(ByteArray(24).also(data::readFully)).order(ByteOrder.LITTLE_ENDIAN)
            val payload = ByteArray(header.getInt(12)).also(data::readFully)
            return Message(header.getInt(0), String(payload).trimEnd('\u0000'))
        }
    }
}
