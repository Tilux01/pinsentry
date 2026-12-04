package com.pinsentry.demo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityEvent;
import com.pinsentry.sdk.SecurityPolicy;

import java.util.List;

public class DashboardActivity extends Activity {
    private TextView tvRiskLevel;
    private TextView tvRiskScore;
    private TextView tvPinning;
    private TextView tvPinCount;
    private TextView tvLastEvent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        TextView tvGreeting = findViewById(R.id.tvGreeting);
        TextView tvBalance = findViewById(R.id.tvBalance);
        TextView tvAccount = findViewById(R.id.tvAccount);
        tvRiskLevel = findViewById(R.id.tvRiskLevel);
        tvRiskScore = findViewById(R.id.tvRiskScore);
        tvPinning = findViewById(R.id.tvPinning);
        tvPinCount = findViewById(R.id.tvPinCount);
        tvLastEvent = findViewById(R.id.tvLastEvent);
        tvGreeting.setText("Good day, Tilux");
        tvBalance.setText("NGN 1,482,600.00");
        tvAccount.setText("Settlement account  *  4471");

        Button btnTransfer = findViewById(R.id.btnTransfer);
        Button btnConsole = findViewById(R.id.btnConsole);
        Button btnRescan = findViewById(R.id.btnRescan);

        btnTransfer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, TransferActivity.class));
            }
        });
        btnConsole.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, ConsoleActivity.class));
            }
        });
        btnRescan.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry.get().log("GUARD", "MANUAL_RESCAN", "operator requested a full device rescan");
                bind();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        bind();
    }

    private void bind() {
        RiskReport report = PinSentry.get().refresh();
        SecurityPolicy policy = PinSentry.get().policy();
        tvRiskLevel.setText(report.getLevel().display());
        tvRiskScore.setText("risk score " + report.getScore() + " of 100");
        tvPinning.setText(policy.getPinningMode().display() + " pinning");
        tvPinCount.setText(PinSentry.get().pins().all().size() + " pinned hosts loaded");
        List<SecurityEvent> events = PinSentry.get().events().snapshot();
        if (events.isEmpty()) {
            tvLastEvent.setText("No security events recorded yet");
        } else {
            SecurityEvent last = events.get(events.size() - 1);
            tvLastEvent.setText(last.getCategory() + "  " + last.getOutcome() + "  " + last.getDetail());
        }
    }
}
