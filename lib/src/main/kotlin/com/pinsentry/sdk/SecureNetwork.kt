package com.pinsentry.sdk

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

class SecureNetwork(
    private val log: EventLog,
    private val policySource: PolicySource,
    private val pinSource: PinSource
) {
    interface PolicySource {
        fun currentPolicy(): SecurityPolicy
    }

    interface PinSource {
        fun pinFor(host: String): Pin?
        fun clearOverrides()
    }

    fun get(url: String, headers: Map<String, String>?): NetworkResult =
        execute("GET", url, null, "application/json", headers)

    fun post(url: String, body: String?, contentType: String, headers: Map<String, String>?): NetworkResult =
        execute("POST", url, body, contentType, headers)

    private fun execute(
        method: String,
        url: String,
        body: String?,
        contentType: String,
        headers: Map<String, String>?
    ): NetworkResult {
        val policy = policySource.currentPolicy()
        if (!policy.isNetworkAllowed) {
            log.record("NETWORK", "BLOCKED", "Policy ${policy.level.name} blocks outbound traffic")
            return NetworkResult.blocked("Blocked by device policy: ${policy.level.display()}")
        }
        var connection: HttpURLConnection? = null
        return try {
            val target = URL(url)
            val host = target.host
            connection = target.openConnection() as HttpURLConnection
            if (connection is HttpsURLConnection) {
                connection.sslSocketFactory = PinnedTls.factoryFor(
                    host,
                    pinSource.pinFor(host),
                    policy.pinningMode,
                    policy.isBackupPinsAllowed,
                    log
                )
            }
            connection.requestMethod = method
            connection.connectTimeout = 10000
            connection.readTimeout = 12000
            connection.setRequestProperty("User-Agent", "PinSentry-Demo/1.0")
            connection.setRequestProperty("Accept", "application/json, text/plain,*/*")
            headers?.forEach { (key, value) ->
                connection.setRequestProperty(key, value)
            }
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", contentType)
                connection.outputStream.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                    out.flush()
                }
            }
            val status = connection.responseCode
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            val payload = read(stream)
            log.record("NETWORK", if (status < 400) "OK" else "HTTP_$status", "$method $url")
            NetworkResult.ok(status, payload)
        } catch (e: PinMismatchException) {
            log.record("NETWORK", "PIN_REJECTED", "Handshake aborted for ${e.host}")
            NetworkResult.pinRejected("Pinned certificate rejected by PinSentry")
        } catch (e: Exception) {
            val message = "${e.javaClass.simpleName}: ${e.message}"
            log.record("NETWORK", "FAILED", "$method $url -> $message")
            NetworkResult.error(message)
        } finally {
            connection?.disconnect()
        }
    }

    private fun read(stream: InputStream?): String {
        if (stream == null) return ""
        return try {
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val chunk = ByteArray(4096)
                var count: Int
                while (input.read(chunk).also { count = it } != -1) {
                    out.write(chunk, 0, count)
                }
                out.toString("UTF-8")
            }
        } catch (_: Exception) {
            ""
        }
    }
}
