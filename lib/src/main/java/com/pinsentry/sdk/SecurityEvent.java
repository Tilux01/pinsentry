package com.pinsentry.sdk;

public final class SecurityEvent {
    private final long timestamp;
    private final String category;
    private final String outcome;
    private final String detail;

    public SecurityEvent(long timestamp, String category, String outcome, String detail) {
        this.timestamp = timestamp;
        this.category = category == null ? "GENERAL" : category;
        this.outcome = outcome == null ? "INFO" : outcome;
        this.detail = detail == null ? "" : detail;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getCategory() {
        return category;
    }

    public String getOutcome() {
        return outcome;
    }

    public String getDetail() {
        return detail;
    }

    public String format() {
        return category + " | " + outcome + " | " + detail;
    }

    @Override
    public String toString() {
        return format();
    }
}
