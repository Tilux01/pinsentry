package com.pinsentry.demo;

import android.content.Context;
import android.util.Log;

import com.pinsentry.sdk.EnvironmentInspector;
import com.pinsentry.sdk.EventLog;
import com.pinsentry.sdk.Pin;
import com.pinsentry.sdk.PinStore;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class Bench {

    private static final String TAG = "PinSentryBench";
    private static final String ASSET = "pinsentry.json";

    private static final String[] FLAGS = {
            "emulator", "root", "debugger", "hook", "signature",
            "installer", "devoptions", "adb", "proxy", "vpn", "lock"
    };

    private static final String[] CHAIN = {
            "proxy", "vpn", "lock", "debugger", "root", "hook", "signature",
    };

    private Bench() {
    }

    public interface Listener {
        void onFinished(String output);
    }

    public static void run(final Context context) {
        run(context, null);
    }

    public static void run(final Context context, final Listener listener) {
        final Context app = context.getApplicationContext();
        Thread t = new Thread(new Runnable() {
            @Override
            public void run() {
                StringBuilder out = new StringBuilder();
                try {
                    execute(app, out);
                } catch (Throwable error) {
                    out.append("FAILED ").append(error);
                }
                final String result = out.toString();
                try {
                    File dir = app.getExternalFilesDir(null);
                    File file = new File(dir, "pinsentry_bench.txt");
                    Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
                    writer.write(result);
                    writer.close();
                    Log.i(TAG, "written " + file.getAbsolutePath());
                } catch (Throwable ignored) {
                }
                for (String line : result.split("\n")) {
                    Log.i(TAG, line);
                }
                if (listener != null) {
                    listener.onFinished(result);
                }
            }
        }, "pinsentry-bench");
        t.setPriority(Thread.NORM_PRIORITY);
        t.start();
    }

    private static void execute(final Context context, final StringBuilder out) {
        PinSentry sdk = PinSentry.get();

        out.append("device ").append(android.os.Build.MANUFACTURER).append(" ")
                .append(android.os.Build.MODEL).append(" / API ")
                .append(android.os.Build.VERSION.SDK_INT).append("\n");
        out.append("cores ").append(Runtime.getRuntime().availableProcessors())
                .append(" heap ").append(Runtime.getRuntime().maxMemory() / (1024 * 1024)).append("MB\n\n");

        out.append("[1] pin store load (JSON parse, ").append(ASSET).append(")\n");
        measure(out, 200, new Job() {
            public void call() {
                PinStore.load(context, ASSET);
            }
        });

        final PinStore store = PinStore.load(context, ASSET);
        out.append("[2] environment signal collection\n");
        measure(out, 300, new Job() {
            public void call() {
                new EnvironmentInspector(context, store, new HashSet<String>()).collect();
            }
        });

        sdk.clearSimulations();
        sdk.refresh();
        out.append("[3] full refresh (collect + score + escalate)\n");
        measure(out, 300, new Job() {
            public void call() {
                PinSentry.get().refresh();
            }
        });

        final Pin pin = store.forHost("api.github.com");
        out.append("[4] pin lookup for host\n");
        measure(out, 5000, new Job() {
            public void call() {
                store.forHost("api.github.com");
            }
        });

        out.append("[5] host wildcard match\n");
        measure(out, 5000, new Job() {
            public void call() {
                if (pin != null) pin.matchesHost("api.github.com");
            }
        });

        final EventLog log = sdk.events();
        out.append("[6] event log record\n");
        measure(out, 5000, new Job() {
            public void call() {
                log.record("bench", "ok", "synthetic");
            }
        });

        out.append("\n[7] single-signal detection matrix\n");
        sdk.clearSimulations();
        RiskReport baseline = sdk.refresh();
        int base = baseline.getScore();
        out.append("baseline ").append(String.valueOf(base)).append(" (")
                .append(baseline.getLevel().display()).append(") before any simulation\n");
        out.append(pad("flag", 14)).append(pad("score", 7)).append(pad("delta", 7))
                .append(pad("level", 15)).append(pad("latency_us", 12)).append("present\n");
        for (String flag : FLAGS) {
            sdk.clearSimulations();
            sdk.simulate(flag);
            long start = System.nanoTime();
            RiskReport report = sdk.refresh();
            long us = (System.nanoTime() - start) / 1000L;
            out.append(pad(flag, 14)).append(pad(String.valueOf(report.getScore()), 7))
                    .append(pad(signed(report.getScore() - base), 7))
                    .append(pad(report.getLevel().display(), 15))
                    .append(pad(String.valueOf(us), 12))
                    .append(present(report)).append("\n");
        }
        sdk.clearSimulations();
        sdk.refresh();

        out.append("\n[8] cumulative escalation\n");
        out.append("emulator excluded: it saturates the scale on its own and masks every other signal\n");
        out.append("start state already carries installer, dev options and adb on this device (baseline 24)\n");
        sdk.clearSimulations();
        sdk.refresh();
        List<String> applied = new ArrayList<String>();
        out.append(pad("added", 12)).append(pad("score", 7)).append(pad("delta", 7))
                .append(pad("level", 15)).append("chain\n");
        int previous = -1;
        for (String flag : CHAIN) {
            sdk.simulate(flag);
            applied.add(flag);
            RiskReport report = sdk.refresh();
            int score = report.getScore();
            out.append(pad(flag, 12)).append(pad(String.valueOf(score), 7))
                    .append(pad(previous < 0 ? "-" : "+" + (score - previous), 7))
                    .append(pad(report.getLevel().display(), 15))
                    .append(join(applied)).append("\n");
            previous = score;
        }
        sdk.clearSimulations();
        sdk.refresh();
        out.append("\nrestored ").append(sdk.refresh().getLevel().display())
                .append(" score ").append(sdk.refresh().getScore()).append("\n");
    }

    private static void measure(StringBuilder out, int runs, Job job) {
        for (int i = 0; i < 20; i++) {
            job.call();
        }
        long[] samples = new long[runs];
        for (int i = 0; i < runs; i++) {
            long start = System.nanoTime();
            job.call();
            samples[i] = System.nanoTime() - start;
        }
        long[] sorted = samples.clone();
        java.util.Arrays.sort(sorted);
        long total = 0;
        for (long s : samples) {
            total += s;
        }
        out.append("  n=").append(runs)
                .append("  mean=").append(fmt(total / runs))
                .append("  p50=").append(fmt(sorted[runs / 2]))
                .append("  p95=").append(fmt(sorted[(int) (runs * 0.95)]))
                .append("  max=").append(fmt(sorted[runs - 1])).append("\n\n");
    }

    private static String fmt(long nanos) {
        return (nanos / 1000L) + "us";
    }

    private static String pad(String value, int width) {
        StringBuilder b = new StringBuilder(value);
        while (b.length() < width) {
            b.append(' ');
        }
        return b.toString();
    }

    private static String signed(int value) {
        return value > 0 ? "+" + value : String.valueOf(value);
    }

    private static String present(RiskReport report) {
        List<String> keys = new ArrayList<String>();
        for (com.pinsentry.sdk.RiskSignal signal : report.getSignals()) {
            if (signal.isPresent()) keys.add(signal.getKey());
        }
        return join(keys);
    }

    private static String join(List<String> values) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) b.append('+');
            b.append(values.get(i));
        }
        return b.toString();
    }

    private interface Job {
        void call();
    }
}
