# Conscrypt refers to these classes of the Android versions before 5, which it finds only there.
-dontwarn com.android.org.conscrypt.SSLParametersImpl
-dontwarn org.apache.harmony.xnet.provider.jsse.SSLParametersImpl

# DebuggingTools.kt clears this field by its name.
-keep class io.github.muntashirakon.adb.SslUtils {
    javax.net.ssl.SSLContext sslContext;
}
