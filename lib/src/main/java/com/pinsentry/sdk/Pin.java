package com.pinsentry.sdk;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Pin {
    private final String host;
    private final boolean includeSubdomains;
    private final List<String> primary;
    private final List<String> backup;

    public Pin(String host, boolean includeSubdomains, List<String> primary, List<String> backup) {
        this.host = host == null ? "" : host.toLowerCase();
        this.includeSubdomains = includeSubdomains;
        this.primary = new ArrayList<>();
        if (primary != null) {
            for (String value : primary) {
                this.primary.add(normalize(value));
            }
        }
        this.backup = new ArrayList<>();
        if (backup != null) {
            for (String value : backup) {
                this.backup.add(normalize(value));
            }
        }
    }

    private static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        if (trimmed.startsWith("sha256/")) {
            return trimmed.substring(7);
        }
        return trimmed;
    }

    public String getHost() {
        return host;
    }

    public boolean isIncludeSubdomains() {
        return includeSubdomains;
    }

    public List<String> getPrimary() {
        return Collections.unmodifiableList(primary);
    }

    public List<String> getBackup() {
        return Collections.unmodifiableList(backup);
    }

    public boolean matchesHost(String candidate) {
        if (candidate == null) {
            return false;
        }
        String value = candidate.toLowerCase();
        if (value.equals(host)) {
            return true;
        }
        return includeSubdomains && value.endsWith("." + host);
    }

    @Override
    public String toString() {
        return host + " primary=" + primary.size() + " backup=" + backup.size();
    }
}
