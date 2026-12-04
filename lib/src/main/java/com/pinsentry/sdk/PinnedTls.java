package com.pinsentry.sdk;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

public final class PinnedTls {
    private static final Map<String, SSLSocketFactory> CACHE = new HashMap<>();

    private PinnedTls() {
    }

    public static SSLSocketFactory factoryFor(String host, Pin pin, PinningMode mode,
                                              boolean backupAllowed, EventLog log) throws Exception {
        String cacheKey = host + "|" + mode.name() + "|" + backupAllowed
                + "|" + (pin == null ? "none" : pin.getPrimary().hashCode() + ":" + pin.getBackup().hashCode());
        synchronized (CACHE) {
            SSLSocketFactory cached = CACHE.get(cacheKey);
            if (cached != null) return cached;
        }
        X509TrustManager system = systemTrustManager();
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[]{
                new PinCheckingTrustManager(system, pin, mode, backupAllowed, host, log)
        }, new SecureRandom());
        SSLSocketFactory factory = context.getSocketFactory();
        synchronized (CACHE) {
            CACHE.put(cacheKey, factory);
        }
        return factory;
    }

    public static void flush() {
        synchronized (CACHE) {
            CACHE.clear();
        }
    }

    private static X509TrustManager systemTrustManager() throws Exception {
        TrustManagerFactory factory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        factory.init((KeyStore) null);
        for (TrustManager manager : factory.getTrustManagers()) {
            if (manager instanceof X509TrustManager) {
                return (X509TrustManager) manager;
            }
        }
        throw new IllegalStateException("No system trust manager available");
    }
}
