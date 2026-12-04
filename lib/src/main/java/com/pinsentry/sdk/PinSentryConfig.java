package com.pinsentry.sdk;

public final class PinSentryConfig {
    private String assetName = "pinsentry.json";
    private int logCapacity = 250;
    private boolean verbose = true;

    public PinSentryConfig assetName(String name) {
        this.assetName = name;
        return this;
    }

    public PinSentryConfig logCapacity(int capacity) {
        this.logCapacity = capacity;
        return this;
    }

    public PinSentryConfig verbose(boolean enabled) {
        this.verbose = enabled;
        return this;
    }

    public String getAssetName() {
        return assetName;
    }

    public int getLogCapacity() {
        return logCapacity;
    }

    public boolean isVerbose() {
        return verbose;
    }
}
