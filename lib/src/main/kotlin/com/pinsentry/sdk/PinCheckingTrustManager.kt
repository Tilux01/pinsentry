package com.pinsentry.sdk

import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

class PinCheckingTrustManager(
    private val delegate: X509TrustManager,
    private val pin: Pin?,
    private val mode: PinningMode,
    private val backupAllowed: Boolean,
    private val host: String,
    private val log: EventLog?
) : X509TrustManager {

    @Throws(CertificateException::class)
    override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {
        delegate.checkClientTrusted(chain, authType)
    }

    @Throws(CertificateException::class)
    override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {
        delegate.checkServerTrusted(chain, authType)
        if (mode == PinningMode.OFF) return
        if (pin == null) {
            record("UNPINNED", "No pin configured for $host")
            return
        }

        val leafHex = if (!chain.isNullOrEmpty()) spkiHash(chain[0]) else null
        val candidates = ArrayList<String>(4)
        if (!chain.isNullOrEmpty()) {
            spkiHash(chain[0])?.let { candidates.add(it) }
            spkiBase64(chain[0])?.let { candidates.add(it) }
        }
        if (chain != null && chain.size > 1) {
            spkiHash(chain[1])?.let { candidates.add(it) }
            spkiBase64(chain[1])?.let { candidates.add(it) }
        }

        for (candidate in candidates) {
            if (pin.primary.contains(candidate)) {
                record("PIN_MATCH", "Verified $host against primary pin")
                return
            }
        }
        if (backupAllowed) {
            for (candidate in candidates) {
                if (pin.backup.contains(candidate)) {
                    record("BACKUP_PIN", "Verified $host against rotation backup pin")
                    return
                }
            }
        }

        val detail = "Chain for $host did not match any configured pin (observed ${shortHash(leafHex)})"
        record("PIN_MISMATCH", detail)
        if (mode == PinningMode.ENFORCE) {
            throw PinMismatchException(host, leafHex)
        }
    }

    private fun record(outcome: String, detail: String) {
        log?.record("PINNING", outcome, detail)
    }

    override fun getAcceptedIssuers(): Array<X509Certificate> = delegate.acceptedIssuers

    companion object {
        private fun shortHash(hash: String?): String {
            if (hash == null) return "unavailable"
            return if (hash.length <= 12) hash else hash.substring(0, 12) + "..."
        }

        @JvmStatic
        fun spkiHash(certificate: X509Certificate): String? = try {
            EnvironmentInspector.sha256Hex(certificate.publicKey.encoded)
        } catch (_: Exception) {
            null
        }

        @JvmStatic
        fun spkiBase64(certificate: X509Certificate): String? = try {
            EnvironmentInspector.sha256Base64(certificate.publicKey.encoded)
        } catch (_: Exception) {
            null
        }
    }
}
