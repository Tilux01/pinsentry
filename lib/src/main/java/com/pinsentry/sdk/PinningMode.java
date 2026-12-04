package com.pinsentry.sdk;

public enum PinningMode {
    OFF,
    REPORT_ONLY,
    ENFORCE;

    public String display() {
        switch (this) {
            case OFF:
                return "Pinning disabled";
            case REPORT_ONLY:
                return "Report only";
            default:
                return "Enforce pins";
        }
    }
}
