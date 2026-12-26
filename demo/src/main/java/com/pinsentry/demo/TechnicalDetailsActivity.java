package com.pinsentry.demo;

import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.pinsentry.sdk.Pin;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.RiskSignal;
import com.pinsentry.sdk.SecurityEvent;
import com.pinsentry.sdk.SecurityPolicy;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class TechnicalDetailsActivity extends AppCompatActivity {
    private TextView tvTechSummary;
    private TextView tvPins;
    private LinearLayout llSignals;
    private LinearLayout llEvents;
    private final SimpleDateFormat clock = new SimpleDateFormat("HH:mm:ss", Locale.US);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_technical_details);

        tvTechSummary = findViewById(R.id.tvTechSummary);
        tvPins = findViewById(R.id.tvPins);
        llSignals = findViewById(R.id.llSignals);
        llEvents = findViewById(R.id.llEvents);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnClearSims).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.clearSimulations();
                sdk.pins().clearOverrides();
                sdk.log("CONTEXT", "CONTEXT_RESET", "simulated signals and pin overrides cleared");
                render();
            }
        });

        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();

        tvTechSummary.setText(report.getScore() + "/100  " + policy.describe());

        StringBuilder pinText = new StringBuilder();
        for (Pin pin : sdk.pins().all()) {
            String hash = pin.getPrimary().isEmpty() ? "none" : pin.getPrimary().get(0);
            String shortHash = hash.length() > 36 ? hash.substring(0, 36) + "…" : hash;
            pinText.append(pin.getHost()).append("\n  ").append(shortHash).append("\n");
        }
        tvPins.setText(pinText.length() == 0 ? getString(R.string.tech_no_pins) : pinText.toString().trim());

        llSignals.removeAllViews();
        List<RiskSignal> signals = report.getSignals();
        for (int i = 0; i < signals.size(); i++) {
            final RiskSignal signal = signals.get(i);
            final boolean isSim = sdk.isSimulated(signal.getKey());
            if (i > 0) {
                View div = new View(this);
                div.setLayoutParams(new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, SentryUi.dp(this, 1)));
                div.setBackgroundColor(ContextCompat.getColor(this, R.color.divider));
                llSignals.addView(div);
            }

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row_ripple);
            row.setClickable(true);
            row.setFocusable(true);
            row.setMinimumHeight(SentryUi.dp(this, 48));
            row.setPadding(SentryUi.dp(this, 16), SentryUi.dp(this, 12), SentryUi.dp(this, 16), SentryUi.dp(this, 12));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    PinSentry cur = PinSentry.get();
                    if (cur.isSimulated(signal.getKey())) {
                        cur.unsimulate(signal.getKey());
                    } else {
                        cur.simulate(signal.getKey());
                    }
                    render();
                }
            });

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

            TextView label = new TextView(this);
            label.setText(signal.getLabel() + (isSim ? " (sim)" : ""));
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            label.setTextColor(ContextCompat.getColor(this, R.color.ink));
            label.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
            col.addView(label);

            TextView detail = new TextView(this);
            detail.setText(signal.getDetail());
            detail.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            detail.setTextColor(ContextCompat.getColor(this, R.color.muted));
            col.addView(detail);

            row.addView(col);

            TextView weight = new TextView(this);
            weight.setText(signal.isPresent() ? "+" + signal.getWeight() : "clear");
            weight.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            weight.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
            weight.setPadding(SentryUi.dp(this, 10), 0, 0, 0);
            weight.setTextColor(ContextCompat.getColor(this, signal.isPresent() ? R.color.danger : R.color.safe));
            row.addView(weight);

            llSignals.addView(row);
        }

        llEvents.removeAllViews();
        List<SecurityEvent> events = sdk.eventsSnapshot();
        if (events.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.tech_no_events);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            empty.setTextColor(ContextCompat.getColor(this, R.color.muted));
            llEvents.addView(empty);
            return;
        }
        int count = Math.min(events.size(), 15);
        for (int i = 0; i < count; i++) {
            SecurityEvent event = events.get(i);
            TextView row = new TextView(this);
            row.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            row.setPadding(0, SentryUi.dp(this, 6), 0, SentryUi.dp(this, 6));
            row.setTypeface(Typeface.MONOSPACE);
            row.setTextColor(ContextCompat.getColor(this, R.color.ink_2));
            row.setText(clock.format(new Date(event.getTimestamp())) + "  " + event.getCategory() + "  " + event.getOutcome() + "\n" + event.getDetail());
            llEvents.addView(row);
        }
    }
}
