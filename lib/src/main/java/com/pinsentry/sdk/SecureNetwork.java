package com.pinsentry.sdk;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Map;

import javax.net.ssl.HttpsURLConnection;

public final class SecureNetwork {
    private final EventLog log;
    private final PolicySource policySource;
    private final PinSource pinSource;

    public interface PolicySource {
        SecurityPolicy currentPolicy();
    }

    public interface PinSource {
        Pin pinFor(String host);
        void clearOverrides();
    }

    public SecureNetwork(EventLog log, PolicySource policySource, PinSource pinSource) {
        this.log = log;
        this.policySource = policySource;
        this.pinSource = pinSource;
    }

    public NetworkResult get(String url, Map<String, String> headers) {
        return execute("GET", url, null, "application/json", headers);
    }

    public NetworkResult post(String url, String body, String contentType, Map<String, String> headers) {
        return execute("POST", url, body, contentType, headers);
    }

    private NetworkResult execute(String method, String url, String body, String contentType,
                                  Map<String, String> headers) {
        SecurityPolicy policy = policySource.currentPolicy();
        if (!policy.isNetworkAllowed()) {
            log.record("NETWORK", "BLOCKED", "Policy " + policy.getLevel().name() + " blocks outbound traffic");
            return NetworkResult.blocked("Blocked by device policy: " + policy.getLevel().display());
        }
        HttpURLConnection connection = null;
        try {
            URL target = new URL(url);
            String host = target.getHost();
            connection = (HttpURLConnection) target.openConnection();
            if (connection instanceof HttpsURLConnection) {
                HttpsURLConnection https = (HttpsURLConnection) connection;
                https.setSSLSocketFactory(PinnedTls.factoryFor(host, pinSource.pinFor(host),
                        policy.getPinningMode(), policy.isBackupPinsAllowed(), log));
            }
            connection.setRequestMethod(method);
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty("User-Agent", "PinSentry-Demo/1.0");
            connection.setRequestProperty("Accept", "application/json, text/plain,*/*");
            if (headers != null) {
                for (Map.Entry<String, String> entry : headers.entrySet()) {
                    connection.setRequestProperty(entry.getKey(), entry.getValue());
                }
            }
            if (body != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", contentType);
                OutputStream out = connection.getOutputStream();
                out.write(body.getBytes("UTF-8"));
                out.flush();
                out.close();
            }
            int status = connection.getResponseCode();
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            String payload = read(stream);
            log.record("NETWORK", status < 400 ? "OK" : "HTTP_" + status, method + " " + url);
            return NetworkResult.ok(status, payload);
        } catch (PinMismatchException e) {
            log.record("NETWORK", "PIN_REJECTED", "Handshake aborted for " + e.getHost());
            return NetworkResult.pinRejected("Pinned certificate rejected by PinSentry");
        } catch (Exception e) {
            String message = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
            log.record("NETWORK", "FAILED", method + " " + url + " -> " + message);
            return NetworkResult.error(message);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private String read(InputStream stream) {
        if (stream == null) return "";
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int count;
            while ((count = stream.read(chunk)) != -1) {
                out.write(chunk, 0, count);
            }
            return out.toString("UTF-8");
        } catch (Exception e) {
            return "";
        } finally {
            try {
                stream.close();
            } catch (Exception ignored) {
            }
        }
    }
}
