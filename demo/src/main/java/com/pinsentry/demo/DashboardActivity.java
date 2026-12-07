package com.pinsentry.demo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

import java.util.Calendar;
import java.util.List;

public class DashboardActivity extends Activity {
    private TextView tvGreeting;
    private TextView tvAccount;
    private TextView tvBalance;
    private TextView tvBalanceNote;
    private TextView tvGuardText;
    private View dotGuard;
    private TextView tvRiskScore;
    private TextView tvPinMode;
    private TextView tvTransferState;
    private TextView tvActivityCount;
    private LinearLayout llActivity;

    private String customer = "4471 0093 2048";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        String extra = getIntent().getStringExtra("customer");
        if (extra != null && !extra.isEmpty()) {
            customer = extra;
        }

        tvGreeting = (TextView) findViewById(R.id.tvGreeting);
        tvAccount = (TextView) findViewById(R.id.tvAccount);
        tvBalance = (TextView) findViewById(R.id.tvBalance);
        tvBalanceNote = (TextView) findViewById(R.id.tvBalanceNote);
        tvGuardText = (TextView) findViewById(R.id.tvGuardText);
        dotGuard = findViewById(R.id.dotGuard);
        tvRiskScore = (TextView) findViewById(R.id.tvRiskScore);
        tvPinMode = (TextView) findViewById(R.id.tvPinMode);
        tvTransferState = (TextView) findViewById(R.id.tvTransferState);
        tvActivityCount = (TextView) findViewById(R.id.tvActivityCount);
        llActivity = (LinearLayout) findViewById(R.id.llActivity);

        sv(R.id.tileSend).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, TransferActivity.class));
            }
        });
        sv(R.id.tileConsole).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, ConsoleActivity.class));
            }
        });
        sv(R.id.tileBench).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Bench.run(DashboardActivity.this);
            }
        });
        sv(R.id.btnSignOut).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry.get().log("AUTH", "SIGN_OUT", "customer session closed from the dashboard");
                startActivity(new Intent(DashboardActivity.this, LoginActivity.class));
                finish();
            }
        });

        tvGreeting.setText(greeting());
        tvAccount.setText("Settlement account  " + customer);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private View sv(int id) {
        return findViewById(id);
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) {
            return "Good morning";
        }
        if (hour < 17) {
            return "Good afternoon";
        }
        return "Good evening";
    }

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        boolean allowed = policy.isSensitiveOpsAllowed();

        tvBalance.setText(DemoLedger.money(DemoLedger.balance()));
        tvBalanceNote.setText("Opening balance  NGN 1,482,600.00");

        dotGuard.setBackgroundResource(allowed ? R.drawable.dot_mint : R.drawable.dot_danger);
        tvGuardText.setText(allowed ? "Verified session" : "Restricted session");
        tvGuardText.setTextColor(getColor(allowed ? R.color.text : R.color.danger));

        tvRiskScore.setText(report.getScore() + "/100");
        tvPinMode.setText(policy.getPinningMode().display());
        tvTransferState.setText(allowed ? "Permitted" : "Blocked");
        tvTransferState.setTextColor(getColor(allowed ? R.color.accent : R.color.danger));

        renderActivity();
    }

    private void renderActivity() {
        llActivity.removeAllViews();
        List<DemoLedger.Txn> txns = DemoLedger.recent();
        tvActivityCount.setText(txns.isEmpty() ? "Empty" : txns.size() + " this session");

        if (txns.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No transfers in this session yet. Authorising a transfer writes the first entry here.");
            empty.setTextColor(getColor(R.color.label));
            empty.setTextSize(13);
            empty.setLineSpacing(dp(3), 1f);
            empty.setPadding(0, dp(10), 0, dp(4));
            llActivity.addView(empty);
            return;
        }

        for (DemoLedger.Txn txn : txns) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(11), 0, dp(11));

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            left.setLayoutParams(leftParams);

            TextView title = new TextView(this);
            title.setText("Transfer to " + txn.to);
            title.setTextColor(getColor(R.color.text));
            title.setTextSize(14);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));

            TextView meta = new TextView(this);
            meta.setText(DemoLedger.stamp(txn.at) + "  ·  Pinned channel");
            meta.setTextColor(getColor(R.color.label));
            meta.setTextSize(11);
            meta.setPadding(0, dp(3), 0, 0);

            left.addView(title);
            left.addView(meta);

            TextView amount = new TextView(this);
            amount.setText((txn.outgoing ? "- " : "+ ") + DemoLedger.money(txn.amountKobo));
            amount.setTextColor(getColor(txn.outgoing ? R.color.danger : R.color.accent));
            amount.setTextSize(14);
            amount.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));

            row.addView(left);
            row.addView(amount);
            llActivity.addView(row);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
