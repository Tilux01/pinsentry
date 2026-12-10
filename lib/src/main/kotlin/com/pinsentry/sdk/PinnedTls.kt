package com.pinsentry.sdk

import java.security.KeyStore
import java.security.SecureRandom
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.TrustManagerFactory
import javax.net.ssl.X509TrustManager

object PinnedTls {
    private val cache = HashMap<String, SSLSocketFactory>()

    @JvmStatic
    @Throws(Exception::class)
    fun factoryFor(
        host: String,
        pin: Pin?,
        mode: PinningMode,
        backupAllowed: Boolean,
        log: EventLog?
    ): SSLSocketFactory {
        val pinKey = if (pin == null) "none" else "${pin.primary.hashCode()}:${pin.backup.hashCode()}"
        val cacheKey = "$host|${mode.name}|$backupAllowed|$pinKey"
        synchronized(cache) {
            cache[cacheKey]?.let { return it }
        }
        val system = systemTrustManager()
        val context = SSLContext.getInstance("TLS")
        context.init(
            null,
            arrayOf<TrustManager>(PinCheckingTrustManager(system, pin, mode, backupAllowed, host, log)),
            SecureRandom()
        )
        val factory = context.socketFactory
        synchronized(cache) {
            cache[cacheKey] = factory
        }
        return factory
    }

    @JvmStatic
    fun flush() {
        synchronized(cache) {
            cache.clear()
        }
    }

    @Throws(Exception::class)
    private fun systemTrustManager(): X509TrustManager {
        val factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        factory.init(null as KeyStore?)
        for (manager in factory.trustManagers) {
            if (manager is X509TrustManager) {
                return manager
            }
        }
        throw IllegalStateException("No system trust manager available")
    }
}
