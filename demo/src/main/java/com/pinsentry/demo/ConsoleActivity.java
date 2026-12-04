package com.pinsentry.demo;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.Pin;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.RiskSignal;
import com.pinsentry.sdk.SecurityEvent;
import com.pinsentry.sdk.SecurityPolicy;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ConsoleActivity extends Activity {
    private static final String TARGET_HOST = "api.github.com";

    private TextView tvScore;
    private TextView tvSummary;
    private LinearLayout llSignals;
    private TextView tvPins;
    private LinearLayout llEvents;
    private TextView tvAction;
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.US);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_console);
        tvScore = findViewById(R.id.tvScore);
        tvSummary = findViewById(R.id.tvSummary);
        llSignals = findViewById(R.id.llSignals);
        tvPins = findViewById(R.id.tvPins);
        llEvents = findViewById(R.id.llEvents);
        tvAction = findViewById(R.id.tvAction);

        bind(R.id.btnSimHostile);
        bind(R.id.btnSimMitm);
        bind(R.id.btnSimReset);

        findViewById(R.id.btnSimHostile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.simulate("root");
                sdk.simulate("hook");
                sdk.simulate("debugger");
                sdk.log("CONTEXT", "HOSTILE_SIMULATED", "root, hook and debugger signals forced on for policy demonstration");
                render("Hostile context simulated. Policy has escalated, so transfers now fail closed.");
            }
        });

        findViewById(R.id.btnSimMitm).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runMitmTest();
            }
        });

        findViewById(R.id.btnSimReset).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.clearSimulations();
                sdk.pins().clearOverrides();
                sdk.log("CONTEXT", "CONTEXT_RESET", "simulated signals and pin overrides cleared");
                render("Device context reset to live readings.");
            }
        });

        render(null);
    }

    private void bind(int id) {
        findViewById(id);
    }

    private void runMitmTest() {
        final PinSentry sdk = PinSentry.get();
        sdk.pins().pinOverride(TARGET_HOST, new ArrayList<String>(Arrays.asList(
                "0000000000000000000000000000000000000000000000000000000000000000")));
        sdk.log("PIN", "ROGUE_PIN_INJECTED", "attacker style pin substituted for " + TARGET_HOST);
        tvAction.setText("Rogue pin injected. Requesting " + TARGET_HOST + " now.");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = sdk.network().get("https://" + TARGET_HOST + "/zen", null);
                sdk.pins().clearOverrides();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!result.isSuccess()) {
                            render("Pinned channel rejected the substituted certificate. Response body never reached the app: " + result.getError());
                        } else {
                            render("Unexpected success, the request should have been rejected.");
                        }
                    }
                });
            }
        }).start();
    }

    private void render(String actionNote) {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        tvScore.setText(report.getScore() + "/100");
        tvSummary.setText(report.getLevel().display() + "  |  " + policy.getPinningMode().display() + "  |  transfer " + (policy.isSensitiveOpsAllowed() ? "permitted" : "blocked"));
        if (actionNote != null) {
            tvAction.setText(actionNote);
        }

        llSignals.removeAllViews();
        for (RiskSignal signal : report.getSignals()) {
            TextView row = new TextView(this);
            row.setTextSize(12f);
            row.setPadding(0, dp(6), 0, dp(6));
            row.setTextColor(signal.isPresent() ? getColor(R.color.danger) : getColor(R.color.muted));
            String mark = signal.isPresent() ? "+" + signal.getWeight() + "  " : "clear  ";
            row.setText(mark + signal.getLabel() + "\n" + signal.getDetail());
            llSignals.addView(row);
        }

        StringBuilder pinText = new StringBuilder();
        for (Pin pin : sdk.pins().all()) {
            String hash = pin.getPrimary().isEmpty() ? "none" : pin.getPrimary().get(0);
            String shortHash = hash.length() > 24 ? hash.substring(0, 24) + "..." : hash;
            pinText.append(pin.getHost()).append("  ").append(shortHash).append("\n");
        }
        tvPins.setText(pinText.length() == 0 ? "No pins loaded" : pinText.toString().trim());

        llEvents.removeAllViews();
        List<SecurityEvent> events = sdk.eventsSnapshot();
        int start = Math.max(0, events.size() - 10);
        for (int i = start; i < events.size(); i++) {
            SecurityEvent event = events.get(i);
            TextView row = new TextView(this);
            row.setTextSize(11f);
            row.setPadding(0, dp(5), 0, dp(5));
            row.setTextColor(getColor(R.color.text));
            row.setText(clock.format(new Date(event.getTimestamp())) + "  " + event.getCategory() + "  " + event.getOutcome() + "\n" + event.getDetail());
            llEvents.addView(row);
        }
        if (events.isEmpty()) {
            TextView row = new TextView(this);
            row.setTextSize(11f);
            row.setTextColor(getColor(R.color.muted));
            row.setText("No events recorded yet");
            llEvents.addView(row);
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }
}
