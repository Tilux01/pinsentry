package com.pinsentry.demo;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.Pin;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskLevel;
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
    private View dotConsoleStatus;
    private TextView tvSignalCount;
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.US);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_console);
        tvScore = (TextView) findViewById(R.id.tvScore);
        tvSummary = (TextView) findViewById(R.id.tvSummary);
        llSignals = (LinearLayout) findViewById(R.id.llSignals);
        tvPins = (TextView) findViewById(R.id.tvPins);
        llEvents = (LinearLayout) findViewById(R.id.llEvents);
        tvAction = (TextView) findViewById(R.id.tvAction);
        dotConsoleStatus = findViewById(R.id.dotConsoleStatus);
        tvSignalCount = (TextView) findViewById(R.id.tvSignalCount);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnRescan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                render("Device signals rescanned.");
                Toast.makeText(ConsoleActivity.this, "Context rescanned", Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.btnSimHostile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.simulate("root");
                sdk.simulate("hook");
                sdk.simulate("debugger");
                sdk.log("CONTEXT", "HOSTILE_SIMULATED", "root, hook and debugger signals forced on for policy demonstration");
                render("Hostile context active — transfers fail closed.");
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

        DockHelper.bind(this, DockHelper.TAB_CONSOLE, true);
        render(null);
    }

    private void runMitmTest() {
        final PinSentry sdk = PinSentry.get();
        sdk.pins().pinOverride(TARGET_HOST, new ArrayList<String>(Arrays.asList(
                "0000000000000000000000000000000000000000000000000000000000000000")));
        sdk.log("PIN", "ROGUE_PIN_INJECTED", "attacker style pin substituted for " + TARGET_HOST);
        tvAction.setText("Rogue pin injected — requesting " + TARGET_HOST + "...");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = sdk.network().get("https://" + TARGET_HOST + "/zen", null);
                sdk.pins().clearOverrides();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (!result.isSuccess()) {
                            render("MITM blocked — channel rejected substituted certificate.");
                        } else {
                            render("Unexpected success — request should have been rejected.");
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
        tvSummary.setText(report.getLevel().display() + "  ·  " + policy.getPinningMode().display() + "  ·  " + (policy.isSensitiveOpsAllowed() ? "Permitted" : "Blocked"));
        if (actionNote != null) {
            tvAction.setText(actionNote);
        }

        if (!policy.isSensitiveOpsAllowed() || report.getLevel() == RiskLevel.COMPROMISED) {
            dotConsoleStatus.setBackgroundResource(R.drawable.dot_danger);
        } else if (report.getLevel() == RiskLevel.ELEVATED) {
            dotConsoleStatus.setBackgroundResource(R.drawable.dot_warn);
        } else {
            dotConsoleStatus.setBackgroundResource(R.drawable.dot_mint);
        }

        List<RiskSignal> signals = report.getSignals();
        int triggered = 0;
        for (RiskSignal s : signals) {
            if (s.isPresent()) triggered++;
        }
        tvSignalCount.setText(triggered + " active · tap to toggle");

        llSignals.removeAllViews();
        for (int i = 0; i < signals.size(); i++) {
            final RiskSignal signal = signals.get(i);
            final boolean isSim = sdk.isSimulated(signal.getKey());
            LinearLayout card = new LinearLayout(this);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                cardLp.topMargin = dp(8);
            }
            card.setLayoutParams(cardLp);
            card.setBackgroundResource(R.drawable.card_bg);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(12), dp(16), dp(12));
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PinSentry cur = PinSentry.get();
                    if (cur.isSimulated(signal.getKey())) {
                        cur.unsimulate(signal.getKey());
                        render("Cleared simulated " + signal.getLabel().toLowerCase() + ".");
                    } else {
                        cur.simulate(signal.getKey());
                        render("Simulated " + signal.getLabel().toLowerCase() + " (+" + signal.getWeight() + ").");
                    }
                }
            });

            FrameLayout badge = new FrameLayout(this);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
            badge.setBackgroundResource(signal.isPresent() ? R.drawable.badge_circle_danger : R.drawable.badge_circle_mint);

            ImageView icon = new ImageView(this);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(17), dp(17), Gravity.CENTER);
            icon.setLayoutParams(iconLp);
            icon.setImageResource(signal.isPresent() ? R.drawable.ic_alert : R.drawable.ic_check);
            icon.setColorFilter(getColor(signal.isPresent() ? R.color.danger : R.color.accentDim));
            badge.addView(icon);
            card.addView(badge);

            LinearLayout column = new LinearLayout(this);
            column.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            colLp.leftMargin = dp(12);
            column.setLayoutParams(colLp);

            TextView label = new TextView(this);
            label.setText(signal.getLabel() + (isSim ? " (sim)" : ""));
            label.setTextSize(14f);
            label.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            label.setTextColor(getColor(R.color.text));
            column.addView(label);

            TextView detail = new TextView(this);
            detail.setText(signal.getDetail());
            detail.setTextSize(11.5f);
            detail.setTextColor(getColor(R.color.muted));
            detail.setPadding(0, dp(2), 0, 0);
            column.addView(detail);

            card.addView(column);

            TextView weight = new TextView(this);
            weight.setText(signal.isPresent() ? "+" + signal.getWeight() : "clear");
            weight.setTextSize(12f);
            weight.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));
            weight.setPadding(dp(10), 0, 0, 0);
            weight.setTextColor(signal.isPresent() ? getColor(R.color.danger) : getColor(R.color.accentDim));
            card.addView(weight);

            llSignals.addView(card);
        }

        StringBuilder pinText = new StringBuilder();
        for (Pin pin : sdk.pins().all()) {
            String hash = pin.getPrimary().isEmpty() ? "none" : pin.getPrimary().get(0);
            String shortHash = hash.length() > 28 ? hash.substring(0, 28) + "..." : hash;
            pinText.append(pin.getHost()).append("  ").append(shortHash).append("\n");
        }
        tvPins.setText(pinText.length() == 0 ? "No pins loaded" : pinText.toString().trim());

        llEvents.removeAllViews();
        List<SecurityEvent> events = sdk.eventsSnapshot();
        int count = Math.min(events.size(), 10);
        for (int i = 0; i < count; i++) {
            SecurityEvent event = events.get(i);
            TextView row = new TextView(this);
            row.setTextSize(11f);
            row.setPadding(0, dp(6), 0, dp(6));
            row.setTypeface(android.graphics.Typeface.MONOSPACE);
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
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
