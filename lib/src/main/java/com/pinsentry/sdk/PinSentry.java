package com.pinsentry.sdk;

import android.content.Context;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class PinSentry {

    private static PinSentry instance;

    private final Context context;
    private final PinSentryConfig config;
    private final PinStore store;
    private final EventLog log;
    private final Set<String> simulations = new LinkedHashSet<String>();
    private final RiskEngine engine;
    private RiskReport report;

    private PinSentry(Context context, PinSentryConfig config) {
        this.context = context.getApplicationContext();
        this.config = config;
        this.store = PinStore.load(this.context, config.getAssetName());
        this.log = new EventLog(config.getLogCapacity());
        this.engine = new RiskEngine(this.context, store, simulations);
        this.report = engine.evaluate();
        log.record("SYSTEM", "INIT", "PinSentry initialised with " + store.all().size() + " pin set(s)");
        log.record("SYSTEM", "BASELINE", report.summary());
    }

    public static synchronized PinSentry init(Context context, PinSentryConfig config) {
        if (instance == null) {
            instance = new PinSentry(context, config == null ? new PinSentryConfig() : config);
        }
        return instance;
    }

    public static synchronized PinSentry init(Context context) {
        return init(context, new PinSentryConfig());
    }

    public static synchronized PinSentry get() {
        if (instance == null) {
            throw new IllegalStateException("PinSentry.init(context) must be called first");
        }
        return instance;
    }

    public static synchronized boolean isInitialised() {
        return instance != null;
    }

    public PinSentryConfig config() {
        return config;
    }

    public PinStore pins() {
        return store;
    }

    public EventLog events() {
        return log;
    }

    public RiskReport report() {
        return report;
    }

    public RiskReport refresh() {
        report = engine.evaluate();
        log.record("CONTEXT", "RESCAN", report.summary());
        return report;
    }

    public SecurityPolicy policy() {
        return SecurityPolicy.forLevel(report.getLevel());
    }

    public SecureNetwork network() {
        return new SecureNetwork(log, new SecureNetwork.PolicySource() {
            @Override
            public SecurityPolicy currentPolicy() {
                return policy();
            }
        }, new SecureNetwork.PinSource() {
            @Override
            public Pin pinFor(String host) {
                return store.forHost(host);
            }

            @Override
            public void clearOverrides() {
                store.clearOverrides();
            }
        });
    }

    public void simulate(String flag) {
        simulations.add(flag);
        log.record("CONTEXT", "SIMULATE", "Forced signal " + flag);
    }

    public void clearSimulations() {
        simulations.clear();
        log.record("CONTEXT", "SIMULATE", "Simulated signals cleared");
    }

    public Set<String> simulations() {
        return Collections.unmodifiableSet(simulations);
    }

    public void log(String category, String outcome, String detail) {
        log.record(category, outcome, detail);
    }

    public List<SecurityEvent> eventsSnapshot() {
        return log.snapshot();
    }
}
