package org.vpndetour.app

import java.io.Closeable
import java.io.DataInputStream
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

internal const val THIS_DEVICE = "127.0.0.1"

/**
 * Carries connections to a port of this device, and nothing from that port unless its answer begins with [opening].
 * Holds its own port until it is closed, which ends every connection on both sides.
 */
internal class Relay(private val target: Int, private val opening: ByteArray = byteArrayOf()) : Closeable {
    private val entrance = ServerSocket(0, 0, InetAddress.getByName(THIS_DEVICE))
    private val sockets = mutableListOf<Socket>()

    @Volatile
    var closed = false
        private set

    val port get() = entrance.localPort

    init {
        thread {
            untilClosed {
                while (true) entrance.accept().let { near -> thread { carry(near, Socket()) } }
            }
        }
    }

    private fun carry(near: Socket, far: Socket) = untilClosed(near, far) {
        keep(near, far)
        far.connect(InetSocketAddress(THIS_DEVICE, target))
        near.tcpNoDelay = true
        far.tcpNoDelay = true
        thread { untilClosed(near, far) { near.getInputStream().copyTo(far.getOutputStream()) } }
        val answer = DataInputStream(far.getInputStream())
        val beginning = ByteArray(opening.size).also(answer::readFully)
        if (beginning.contentEquals(opening)) {
            near.getOutputStream().write(beginning)
            answer.copyTo(near.getOutputStream())
        }
    }

    private fun untilClosed(vararg ends: Closeable, work: () -> Unit) = try {
        work()
    } catch (e: IOException) {
        // The relay is closed, or a side has closed its connection.
    } finally {
        ends.forEach(Closeable::close)
    }

    @Synchronized
    private fun keep(vararg ends: Socket) {
        sockets += ends
        if (closed) ends.forEach(Socket::close)
    }

    @Synchronized
    override fun close() {
        closed = true
        entrance.close()
        sockets.forEach(Socket::close)
    }
}
