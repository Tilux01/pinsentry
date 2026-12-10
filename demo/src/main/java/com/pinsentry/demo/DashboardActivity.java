package com.pinsentry.demo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskLevel;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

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

        View.OnClickListener openSend = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, TransferActivity.class));
            }
        };
        View.OnClickListener openConsole = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, ConsoleActivity.class));
            }
        };
        View.OnClickListener runBench = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(DashboardActivity.this, "Running on-device benchmark...", Toast.LENGTH_SHORT).show();
                Bench.run(DashboardActivity.this);
            }
        };

        sv(R.id.tileSend).setOnClickListener(openSend);
        sv(R.id.tileConsole).setOnClickListener(openConsole);
        sv(R.id.ivAvatar).setOnClickListener(openConsole);
        sv(R.id.btnViewAllPosture).setOnClickListener(openConsole);
        sv(R.id.cardRiskMini).setOnClickListener(openConsole);
        sv(R.id.cardPinSummary).setOnClickListener(openConsole);
        sv(R.id.tileBench).setOnClickListener(runBench);
        sv(R.id.cardBenchRow).setOnClickListener(runBench);

        sv(R.id.llRescan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refreshAll();
                Toast.makeText(DashboardActivity.this, "Context rescanned", Toast.LENGTH_SHORT).show();
            }
        });

        sv(R.id.btnSignOut).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseRepo.auth().signOut();
                DemoLedger.resetSession();
                PinSentry.get().log("AUTH", "SIGN_OUT", "customer session closed from the dashboard");
                startActivity(new Intent(DashboardActivity.this, LoginActivity.class));
                finish();
            }
        });

        DockHelper.bind(this, DockHelper.TAB_HOME, true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    private void refreshAll() {
        render();
        FirebaseUser user = FirebaseRepo.currentUser();
        if (user != null) {
            FirebaseRepo.syncUserLedger(user.getUid(), new FirebaseRepo.Callback() {
                @Override
                public void onComplete(boolean ok, String error) {
                    if (ok && !isFinishing()) {
                        render();
                    }
                }
            });
        }
    }

    private View sv(int id) {
        return findViewById(id);
    }

    private String greeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String base = hour < 12 ? "Good morning" : (hour < 17 ? "Good afternoon" : "Good evening");
        String name = DemoLedger.fullName();
        if (name == null || name.isEmpty()) {
            FirebaseUser u = FirebaseRepo.currentUser();
            if (u != null && u.getDisplayName() != null) {
                name = u.getDisplayName();
            }
        }
        if (name != null && !name.isEmpty()) {
            String first = name.split("\\s+")[0];
            return base + ", " + first;
        }
        return base;
    }

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        boolean transferAllowed = policy.isSensitiveOpsAllowed();
        boolean networkAllowed = policy.isNetworkAllowed();

        tvAccount.setText("Settlement · " + DemoLedger.customerNumber());
        tvBalance.setText(DemoLedger.money(DemoLedger.balance()));
        tvBalanceNote.setText(greeting() + " · " + report.getLevel().display() + " (" + report.getScore() + "/100)");
        tvGreeting.setText("View all");

        if (!networkAllowed || report.getLevel() == RiskLevel.COMPROMISED) {
            dotGuard.setBackgroundResource(R.drawable.dot_danger);
            tvGuardText.setText("Restricted · Blocked");
            tvGuardText.setTextColor(getColor(R.color.danger));
        } else if (!transferAllowed || report.getLevel() == RiskLevel.ELEVATED) {
            dotGuard.setBackgroundResource(R.drawable.dot_warn);
            tvGuardText.setText("Read-only · Transfers blocked");
            tvGuardText.setTextColor(getColor(R.color.warn));
        } else {
            dotGuard.setBackgroundResource(R.drawable.dot_mint);
            tvGuardText.setText("Synchronized · " + report.getLevel().display());
            tvGuardText.setTextColor(getColor(R.color.heroText));
        }

        tvRiskScore.setText(report.getScore() + "/100");
        tvPinMode.setText(policy.getPinningMode().display());
        tvTransferState.setText(transferAllowed ? "Permitted" : "Blocked");
        tvTransferState.setTextColor(getColor(transferAllowed ? R.color.accentDim : R.color.danger));

        renderActivity();
    }

    private void renderActivity() {
        llActivity.removeAllViews();
        List<DemoLedger.Txn> txns = DemoLedger.recent();
        tvActivityCount.setText(txns.isEmpty() ? "Empty" : txns.size() + " this session");

        if (txns.isEmpty()) {
            LinearLayout card = new LinearLayout(this);
            card.setBackgroundResource(R.drawable.card_bg);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(14), dp(16), dp(14));

            FrameLayout badge = new FrameLayout(this);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            badge.setBackgroundResource(R.drawable.badge_circle_blue);

            ImageView icon = new ImageView(this);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER);
            icon.setLayoutParams(iconLp);
            icon.setImageResource(R.drawable.ic_send);
            icon.setColorFilter(getColor(R.color.badgeBlueTint));
            badge.addView(icon);

            TextView empty = new TextView(this);
            LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            textLp.leftMargin = dp(12);
            empty.setLayoutParams(textLp);
            empty.setText("No transfers yet. Authorising a transfer writes the first entry here.");
            empty.setTextColor(getColor(R.color.muted));
            empty.setTextSize(12.5f);
            empty.setLineSpacing(dp(2), 1f);

            card.addView(badge);
            card.addView(empty);
            llActivity.addView(card);
            return;
        }

        for (int i = 0; i < txns.size(); i++) {
            DemoLedger.Txn txn = txns.get(i);
            LinearLayout card = new LinearLayout(this);
            LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) {
                cardLp.topMargin = dp(10);
            }
            card.setLayoutParams(cardLp);
            card.setBackgroundResource(R.drawable.card_bg);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(14), dp(14), dp(16), dp(14));

            FrameLayout badge = new FrameLayout(this);
            badge.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
            badge.setBackgroundResource(txn.outgoing ? R.drawable.badge_circle_amber : R.drawable.badge_circle_mint);

            ImageView icon = new ImageView(this);
            FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER);
            icon.setLayoutParams(iconLp);
            icon.setImageResource(txn.outgoing ? R.drawable.ic_send : R.drawable.ic_receive);
            icon.setColorFilter(getColor(txn.outgoing ? R.color.warn : R.color.accentDim));
            badge.addView(icon);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            leftParams.leftMargin = dp(12);
            left.setLayoutParams(leftParams);

            TextView title = new TextView(this);
            title.setText(txn.to);
            title.setTextColor(getColor(R.color.text));
            title.setTextSize(14);
            title.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));

            TextView meta = new TextView(this);
            meta.setText(DemoLedger.stamp(txn.at) + " · Pinned TLS");
            meta.setTextColor(getColor(R.color.label));
            meta.setTextSize(12);
            meta.setPadding(0, dp(2), 0, 0);

            left.addView(title);
            left.addView(meta);

            TextView amount = new TextView(this);
            amount.setText((txn.outgoing ? "-" : "+") + DemoLedger.money(txn.amountKobo));
            amount.setTextColor(getColor(R.color.text));
            amount.setTextSize(14);
            amount.setTypeface(android.graphics.Typeface.create("sans-serif-medium", 0));

            card.addView(badge);
            card.addView(left);
            card.addView(amount);
            llActivity.addView(card);
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
