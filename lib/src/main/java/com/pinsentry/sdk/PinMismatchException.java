package com.pinsentry.sdk;

import java.security.cert.CertificateException;

public final class PinMismatchException extends CertificateException {
    private final String host;
    private final String observed;

    public PinMismatchException(String host, String observed) {
        super("Certificate pin mismatch for " + host);
        this.host = host;
        this.observed = observed;
    }

    public String getHost() { return host; }
    public String getObserved() { return observed; }
}
