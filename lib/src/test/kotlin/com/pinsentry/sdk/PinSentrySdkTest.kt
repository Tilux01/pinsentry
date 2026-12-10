package com.pinsentry.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.security.Principal
import java.security.PublicKey
import java.security.cert.X509Certificate
import java.util.Date
import javax.net.ssl.X509TrustManager

class PinSentrySdkTest {

    @Test
    fun riskLevelsMapScoreBandsCorrectly() {
        assertEquals(RiskLevel.TRUSTED, RiskLevel.fromScore(0))
        assertEquals(RiskLevel.TRUSTED, RiskLevel.fromScore(19))
        assertEquals(RiskLevel.GUARDED, RiskLevel.fromScore(20))
        assertEquals(RiskLevel.GUARDED, RiskLevel.fromScore(44))
        assertEquals(RiskLevel.ELEVATED, RiskLevel.fromScore(45))
        assertEquals(RiskLevel.ELEVATED, RiskLevel.fromScore(69))
        assertEquals(RiskLevel.COMPROMISED, RiskLevel.fromScore(70))
        assertEquals(RiskLevel.COMPROMISED, RiskLevel.fromScore(100))
    }

    @Test
    fun securityPolicyEnforcesPinningAtAllLevelsAndBlocksSensitiveOpsAtElevated() {
        val trusted = SecurityPolicy.forLevel(RiskLevel.TRUSTED)
        assertEquals(PinningMode.ENFORCE, trusted.pinningMode)
        assertTrue(trusted.isBackupPinsAllowed)
        assertTrue(trusted.isNetworkAllowed)
        assertTrue(trusted.isSensitiveOpsAllowed)
        assertFalse(trusted.isStepUpRequired)

        val elevated = SecurityPolicy.forLevel(RiskLevel.ELEVATED)
        assertEquals(PinningMode.ENFORCE, elevated.pinningMode)
        assertFalse(elevated.isBackupPinsAllowed)
        assertTrue(elevated.isNetworkAllowed)
        assertFalse(elevated.isSensitiveOpsAllowed)
        assertTrue(elevated.isStepUpRequired)

        val compromised = SecurityPolicy.forLevel(RiskLevel.COMPROMISED)
        assertEquals(PinningMode.ENFORCE, compromised.pinningMode)
        assertFalse(compromised.isBackupPinsAllowed)
        assertFalse(compromised.isNetworkAllowed)
        assertFalse(compromised.isSensitiveOpsAllowed)
        assertTrue(compromised.isStepUpRequired)
    }

    @Test
    fun pinMatchesExactAndSubdomainsAndNormalizesPrefix() {
        val pin = Pin("api.example.com", true, listOf("sha256/abc123"), emptyList())
        assertTrue(pin.matchesHost("api.example.com"))
        assertTrue(pin.matchesHost("v2.api.example.com"))
        assertFalse(pin.matchesHost("evil-api.example.com"))
        assertEquals(listOf("abc123"), pin.primary)
    }

    @Test(expected = PinMismatchException::class)
    fun trustManagerRejectsMismatchedCertificateInEnforceMode() {
        val cert = fakeCert(byteArrayOf(1, 2, 3, 4))
        val pin = Pin("api.example.com", false, listOf("0".repeat(64)), emptyList())
        val tm = PinCheckingTrustManager(
            delegate = permissiveDelegate(),
            pin = pin,
            mode = PinningMode.ENFORCE,
            backupAllowed = true,
            host = "api.example.com",
            log = EventLog(10)
        )
        tm.checkServerTrusted(arrayOf(cert), "RSA")
    }

    @Test
    fun trustManagerAcceptsMatchingHexAndBase64SpkiPinsAndRespectsBackupFlag() {
        val cert = fakeCert(byteArrayOf(9, 8, 7, 6))
        val hexHash = EnvironmentInspector.sha256Hex(cert.publicKey.encoded)!!
        val b64Hash = EnvironmentInspector.sha256Base64(cert.publicKey.encoded)!!

        val log = EventLog(10)
        PinCheckingTrustManager(
            delegate = permissiveDelegate(),
            pin = Pin("api.example.com", false, listOf(hexHash), emptyList()),
            mode = PinningMode.ENFORCE,
            backupAllowed = false,
            host = "api.example.com",
            log = log
        ).checkServerTrusted(arrayOf(cert), "RSA")
        assertEquals("PIN_MATCH", log.snapshot().first().outcome)

        PinCheckingTrustManager(
            delegate = permissiveDelegate(),
            pin = Pin("api.example.com", false, listOf("sha256/$b64Hash"), emptyList()),
            mode = PinningMode.ENFORCE,
            backupAllowed = false,
            host = "api.example.com",
            log = log
        ).checkServerTrusted(arrayOf(cert), "RSA")
        assertEquals("PIN_MATCH", log.snapshot().first().outcome)

        var rejectedBackup = false
        try {
            PinCheckingTrustManager(
                delegate = permissiveDelegate(),
                pin = Pin("api.example.com", false, listOf("0".repeat(64)), listOf(hexHash)),
                mode = PinningMode.ENFORCE,
                backupAllowed = false,
                host = "api.example.com",
                log = log
            ).checkServerTrusted(arrayOf(cert), "RSA")
        } catch (_: PinMismatchException) {
            rejectedBackup = true
        }
        assertTrue(rejectedBackup)
    }

    @Test
    fun eventLogBoundsCapacityAndRecordsNewestFirst() {
        val log = EventLog(2)
        log.record("A", "1", "first")
        log.record("B", "2", "second")
        log.record("C", "3", "third")
        val snap = log.snapshot()
        assertEquals(2, snap.size)
        assertEquals("C", snap[0].category)
        assertEquals("B", snap[1].category)
    }

    private fun permissiveDelegate(): X509TrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
        override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    private fun fakeCert(keyBytes: ByteArray): X509Certificate {
        val pub = object : PublicKey {
            override fun getAlgorithm(): String = "RSA"
            override fun getFormat(): String = "X.509"
            override fun getEncoded(): ByteArray = keyBytes
        }
        return object : X509Certificate() {
            override fun getPublicKey(): PublicKey = pub
            override fun getEncoded(): ByteArray = keyBytes
            override fun verify(key: PublicKey?) {}
            override fun verify(key: PublicKey?, sigProvider: String?) {}
            override fun toString(): String = "FakeCert"
            override fun hasUnsupportedCriticalExtension(): Boolean = false
            override fun getCriticalExtensionOIDs(): MutableSet<String> = mutableSetOf()
            override fun getNonCriticalExtensionOIDs(): MutableSet<String> = mutableSetOf()
            override fun getExtensionValue(oid: String?): ByteArray? = null
            override fun checkValidity() {}
            override fun checkValidity(date: Date?) {}
            override fun getVersion(): Int = 3
            override fun getSerialNumber(): BigInteger = BigInteger.ONE
            override fun getIssuerDN(): Principal = Principal { "CN=Test" }
            override fun getSubjectDN(): Principal = Principal { "CN=Test" }
            override fun getNotBefore(): Date = Date(0)
            override fun getNotAfter(): Date = Date(Long.MAX_VALUE)
            override fun getTBSCertificate(): ByteArray = keyBytes
            override fun getSignature(): ByteArray = keyBytes
            override fun getSigAlgName(): String = "SHA256withRSA"
            override fun getSigAlgOID(): String = "1.2.840.113549.1.1.11"
            override fun getSigAlgParams(): ByteArray? = null
            override fun getIssuerUniqueID(): BooleanArray? = null
            override fun getSubjectUniqueID(): BooleanArray? = null
            override fun getKeyUsage(): BooleanArray? = null
            override fun getBasicConstraints(): Int = -1
        }
    }
}
