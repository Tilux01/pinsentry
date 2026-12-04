package com.pinsentry.sdk;

import java.util.Collections;
import java.util.List;

public final class RiskReport {
    private final int score;
    private final RiskLevel level;
    private final List<RiskSignal> signals;
    private final long computedAt;

    public RiskReport(int score, RiskLevel level, List<RiskSignal> signals, long computedAt) {
        this.score = score;
        this.level = level;
        this.signals = Collections.unmodifiableList(signals);
        this.computedAt = computedAt;
    }

    public int getScore() { return score; }
    public RiskLevel getLevel() { return level; }
    public List<RiskSignal> getSignals() { return signals; }
    public long getComputedAt() { return computedAt; }

    public String summary() {
        StringBuilder sb = new StringBuilder();
        sb.append(level.name()).append(" (").append(score).append("/100)");
        for (RiskSignal s : signals) {
            if (s.isPresent()) {
                sb.append("\n- ").append(s.getLabel()).append(": ").append(s.getDetail());
            }
        }
        return sb.toString();
    }
}
