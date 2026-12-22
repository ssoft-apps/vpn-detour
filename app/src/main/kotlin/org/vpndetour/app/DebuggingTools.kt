package org.vpndetour.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Process
import io.github.muntashirakon.adb.AbsAdbConnectionManager
import io.github.muntashirakon.adb.AdbConnection
import org.bouncycastle.asn1.ASN1Encoding
import org.bouncycastle.asn1.ASN1Integer
import org.bouncycastle.asn1.DERBitString
import org.bouncycastle.asn1.DERNull
import org.bouncycastle.asn1.DERSequence
import org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.AlgorithmIdentifier
import org.bouncycastle.asn1.x509.SubjectPublicKeyInfo
import org.bouncycastle.asn1.x509.Time
import org.bouncycastle.asn1.x509.V3TBSCertificateGenerator
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date
import java.util.concurrent.BlockingQueue
import java.util.concurrent.FutureTask
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

private const val GRANT_MILLIS = 40_000L
private const val GRANT_CHECK_MILLIS = 100L
private const val OFFERED_MESSAGE_SIZE = 1024 * 1024
private const val UIDS_PER_USER = 100_000
private val START_TLS = "STLS".toByteArray()

/** Holds the debugging key in memory only, until it is closed. */
internal class DebuggingTools : AbsAdbConnectionManager() {
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val certificate = selfSigned(pair)

    init {
        forgetEarlierKey()
    }

    public override fun getPrivateKey() = pair.private

    public override fun getCertificate() = certificate

    override fun getDeviceName() = "VPN Detour"

    override fun close() = try {
        super.close()
    } finally {
        forgetEarlierKey()
    }
}

// The library keeps the TLS context, with the key it was first made for, until the process ends.
private fun forgetEarlierKey() {
    Class.forName("io.github.muntashirakon.adb.SslUtils").getDeclaredField("sslContext").apply { isAccessible = true }.set(null, null)
}

internal fun selfSigned(pair: KeyPair): X509Certificate {
    val name = X500Name("CN=VPN Detour")
    val now = System.currentTimeMillis()
    val day = TimeUnit.DAYS.toMillis(1)
    val algorithm = AlgorithmIdentifier(PKCSObjectIdentifiers.sha256WithRSAEncryption, DERNull.INSTANCE)
    val content = V3TBSCertificateGenerator().apply {
        setSerialNumber(ASN1Integer(1))
        setSignature(algorithm)
        setIssuer(name)
        setSubject(name)
        setStartDate(Time(Date(now - day)))
        setEndDate(Time(Date(now + day)))
        setSubjectPublicKeyInfo(SubjectPublicKeyInfo.getInstance(pair.public.encoded))
    }.generateTBSCertificate()
    val signature = Signature.getInstance("SHA256withRSA").run {
        initSign(pair.private)
        update(content.getEncoded(ASN1Encoding.DER))
        sign()
    }
    val certificate = DERSequence(arrayOf(content, algorithm, DERBitString(signature))).encoded
    return CertificateFactory.getInstance("X.509").generateCertificate(certificate.inputStream()) as X509Certificate
}

internal fun pairAndGrant(context: Context, port: Int, code: String): PairingResult {
    var paired = false
    return try {
        DebuggingTools().use { tools ->
            Relay(port).use { relay ->
                paired = pair(tools, relay, code)
                when {
                    !paired -> PairingResult.REFUSED
                    connectAndGrant(tools, context) -> PairingResult.GRANTED
                    else -> PairingResult.NOT_GRANTED
                }
            }
        }
    } catch (e: Exception) {
        if (paired) PairingResult.NOT_GRANTED else PairingResult.REFUSED
    }
}

// The library waits for the answer to the pairing without a limit and without heeding an interruption.
private fun pair(tools: DebuggingTools, relay: Relay, code: String): Boolean {
    val pairing = FutureTask { tools.pair(THIS_DEVICE, relay.port, code) }
    val thread = thread { pairing.run() }
    return try {
        pairing.get()
    } catch (e: Exception) {
        relay.close()
        throw e
    } finally {
        thread.join()
    }
}

private fun connectAndGrant(tools: DebuggingTools, context: Context): Boolean {
    val ports = LinkedBlockingQueue<Int>()
    val user = Process.myUid() / UIDS_PER_USER
    val command = "shell:pm grant --user $user ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}"
    return watchPort(context, CONNECT_SERVICE) { if (it != PortWatch.NO_PORT) ports.put(it) }.use {
        runThroughAny(tools, ports, command, GRANT_MILLIS) { context.hasSecureSettingsPermission() }
    }
}

/** Any app can announce a port of its own, so the command goes to every one of [ports] at once until it is [done]. */
internal fun runThroughAny(tools: DebuggingTools, ports: BlockingQueue<Int>, command: String, millis: Long, done: () -> Boolean): Boolean {
    val end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(millis)
    val relays = mutableListOf<Relay>()
    val threads = mutableListOf<Thread>()
    try {
        while (!done()) {
            if (System.nanoTime() > end) return false
            val port = ports.poll(GRANT_CHECK_MILLIS, TimeUnit.MILLISECONDS) ?: continue
            val relay = Relay(port, START_TLS).also(relays::add)
            threads += Thread(Connections) { run(tools, relay, command, millis) }.apply { start() }
        }
        return true
    } finally {
        relays.forEach(Relay::close)
        threads.forEach(Thread::interrupt)
        threads.forEach(Thread::join)
    }
}

// The library allocates as much memory as the other side asks for, also in a thread of its own, which joins the group of its maker.
private object Connections : ThreadGroup("connections") {
    override fun uncaughtException(thread: Thread, error: Throwable) = Unit
}

private fun run(tools: DebuggingTools, relay: Relay, command: String, millis: Long) = try {
    relay.use {
        AdbConnection.create(THIS_DEVICE, relay.port, tools.getPrivateKey(), tools.getCertificate(), Build.VERSION.SDK_INT).use {
            // Before TLS the library signs whatever it is asked to, and only an open relay keeps such a request from it.
            if (!relay.closed && it.connect(millis, TimeUnit.MILLISECONDS, false) && it.maxData <= OFFERED_MESSAGE_SIZE) {
                it.open(command)
                Thread.sleep(millis)
            }
        }
    }
} catch (e: Exception) {
    // This port does not lead to the debugging tools, or the attempt has ended.
}
