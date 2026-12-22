package org.vpndetour.app

import android.Manifest
import android.content.Context
import android.os.Build
import android.os.Process
import io.github.muntashirakon.adb.AbsAdbConnectionManager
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
import java.util.concurrent.TimeUnit

internal const val THIS_DEVICE = "127.0.0.1"
private const val CONNECT_MILLIS = 15_000L
private const val GRANT_MILLIS = 10_000L
private const val GRANT_CHECK_MILLIS = 100L
private const val UIDS_PER_USER = 100_000

/** Holds the debugging key in memory only, until it is closed. */
internal class DebuggingTools : AbsAdbConnectionManager() {
    private val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
    private val certificate = selfSigned(pair)

    init {
        forgetEarlierKey()
        api = Build.VERSION.SDK_INT
        setTimeout(CONNECT_MILLIS, TimeUnit.MILLISECONDS)
    }

    public override fun getPrivateKey() = pair.private

    override fun getCertificate() = certificate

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
            paired = tools.pair(THIS_DEVICE, port, code)
            when {
                !paired -> PairingResult.REFUSED
                connect(tools, context) && grant(tools, context) -> PairingResult.GRANTED
                else -> PairingResult.NOT_GRANTED
            }
        }
    } catch (e: Exception) {
        if (paired) PairingResult.NOT_GRANTED else PairingResult.REFUSED
    }
}

private fun connect(tools: DebuggingTools, context: Context): Boolean {
    val port = awaitPort(context, CONNECT_SERVICE, CONNECT_MILLIS) ?: return false
    return tools.connect(THIS_DEVICE, port)
}

private fun grant(tools: DebuggingTools, context: Context): Boolean {
    if (Thread.interrupted()) return false
    val user = Process.myUid() / UIDS_PER_USER
    tools.openStream("shell:pm grant --user $user ${context.packageName} ${Manifest.permission.WRITE_SECURE_SETTINGS}")
    repeat((GRANT_MILLIS / GRANT_CHECK_MILLIS).toInt()) {
        if (context.hasSecureSettingsPermission()) return true
        Thread.sleep(GRANT_CHECK_MILLIS)
    }
    return context.hasSecureSettingsPermission()
}
