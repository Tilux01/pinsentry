package com.pinsentry.sdk;

public final class RiskSignal {
    private final String key;
    private final String label;
    private final int weight;
    private final boolean present;
    private final String detail;

    public RiskSignal(String key, String label, int weight, boolean present, String detail) {
        this.key = key;
        this.label = label;
        this.weight = weight;
        this.present = present;
        this.detail = detail;
    }

    public String getKey() { return key; }
    public String getLabel() { return label; }
    public int getWeight() { return weight; }
    public boolean isPresent() { return present; }
    public String getDetail() { return detail; }
}
