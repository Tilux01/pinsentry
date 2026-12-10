package com.pinsentry.sdk

import java.security.cert.CertificateException

class PinMismatchException(
    val host: String,
    val observed: String?
) : CertificateException("Certificate pin mismatch for $host")
