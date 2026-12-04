package com.pinsentry.sdk;

public enum RiskLevel {
    TRUSTED,
    GUARDED,
    ELEVATED,
    COMPROMISED;

    public static RiskLevel fromScore(int score) {
        if (score >= 70) return COMPROMISED;
        if (score >= 45) return ELEVATED;
        if (score >= 20) return GUARDED;
        return TRUSTED;
    }

    public String display() {
        switch (this) {
            case COMPROMISED: return "Compromised";
            case ELEVATED: return "Elevated";
            case GUARDED: return "Guarded";
            default: return "Trusted";
        }
    }
}
