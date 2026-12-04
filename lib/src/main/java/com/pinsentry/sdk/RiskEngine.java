package com.pinsentry.sdk;

import android.content.Context;

import java.util.List;
import java.util.Set;

public final class RiskEngine {
    private final Context context;
    private final PinStore store;
    private final Set<String> simulated;

    public RiskEngine(Context context, PinStore store, Set<String> simulated) {
        this.context = context;
        this.store = store;
        this.simulated = simulated;
    }

    public RiskReport evaluate() {
        List<RiskSignal> signals = new EnvironmentInspector(context, store, simulated).collect();
        int total = 0;
        for (RiskSignal s : signals) {
            if (s.isPresent()) total += s.getWeight();
        }
        if (total > 100) total = 100;
        return new RiskReport(total, RiskLevel.fromScore(total), signals, System.currentTimeMillis());
    }
}
