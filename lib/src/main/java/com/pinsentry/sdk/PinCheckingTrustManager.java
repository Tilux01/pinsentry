package com.pinsentry.sdk;

import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;

import javax.net.ssl.X509TrustManager;

public final class PinCheckingTrustManager implements X509TrustManager {
    private final X509TrustManager delegate;
    private final Pin pin;
    private final PinningMode mode;
    private final boolean backupAllowed;
    private final String host;
    private final EventLog log;

    public PinCheckingTrustManager(X509TrustManager delegate, Pin pin, PinningMode mode,
                                   boolean backupAllowed, String host, EventLog log) {
        this.delegate = delegate;
        this.pin = pin;
        this.mode = mode;
        this.backupAllowed = backupAllowed;
        this.host = host;
        this.log = log;
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        delegate.checkClientTrusted(chain, authType);
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
        delegate.checkServerTrusted(chain, authType);
        if (mode == PinningMode.OFF) return;
        if (pin == null) {
            record("UNPINNED", "No pin configured for " + host);
            return;
        }
        String observed = chain != null && chain.length > 0 ? spkiHash(chain[0]) : null;
        List<String> evaluated = new ArrayList<>();
        evaluated.add(observed);
        if (chain != null && chain.length > 1) {
            evaluated.add(spkiHash(chain[1]));
        }
        for (String candidate : evaluated) {
            if (candidate != null && pin.getPrimary().contains(candidate)) {
                record("PIN_MATCH", "Verified " + host + " against primary pin");
                return;
            }
        }
        if (backupAllowed) {
            for (String candidate : evaluated) {
                if (candidate != null && pin.getBackup().contains(candidate)) {
                    record("BACKUP_PIN", "Verified " + host + " against rotation backup pin");
                    return;
                }
            }
        }
        String detail = "Chain for " + host + " did not match any configured pin (observed " + shortHash(observed) + ")";
        record("PIN_MISMATCH", detail);
        if (mode == PinningMode.ENFORCE) {
            throw new PinMismatchException(host, observed);
        }
    }

    private void record(String outcome, String detail) {
        if (log != null) {
            log.record("PINNING", outcome, detail);
        }
    }

    private static String shortHash(String hash) {
        if (hash == null) return "unavailable";
        return hash.length() <= 12 ? hash : hash.substring(0, 12) + "...";
    }

    static String spkiHash(X509Certificate certificate) {
        try {
            return EnvironmentInspector.sha256Hex(certificate.getPublicKey().getEncoded());
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return delegate.getAcceptedIssuers();
    }
}
