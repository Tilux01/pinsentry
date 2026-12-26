package com.pinsentry.demo;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

import java.util.List;

public class DashboardActivity extends AppCompatActivity {
    private static final String PREFS = "sentry_ui_prefs";
    private static final String KEY_HIDE_BALANCE = "hide_balance";

    private View testBanner;
    private TextView tvGreetingSub;
    private TextView tvGreetingName;
    private TextView tvAvatarInitials;
    private View statusCard;
    private TextView tvBalance;
    private TextView tvAccount;
    private ImageButton btnToggleBalance;
    private View tileSendIconBox;
    private ImageView ivTileSendIcon;
    private TextView tvTileSendTitle;
    private View pillSendPaused;
    private ImageView ivPillPausedLock;
    private TextView tvPillPausedLabel;
    private LinearLayout llActivityCard;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);

        testBanner = findViewById(R.id.testBanner);
        tvGreetingSub = findViewById(R.id.tvGreetingSub);
        tvGreetingName = findViewById(R.id.tvGreetingName);
        tvAvatarInitials = findViewById(R.id.tvAvatarInitials);
        statusCard = findViewById(R.id.statusCard);
        tvBalance = findViewById(R.id.tvBalance);
        tvAccount = findViewById(R.id.tvAccount);
        btnToggleBalance = findViewById(R.id.btnToggleBalance);
        tileSendIconBox = findViewById(R.id.tileSendIconBox);
        ivTileSendIcon = findViewById(R.id.ivTileSendIcon);
        tvTileSendTitle = findViewById(R.id.tvTileSendTitle);
        pillSendPaused = findViewById(R.id.pillSendPaused);
        ivPillPausedLock = findViewById(R.id.ivPillPausedLock);
        tvPillPausedLabel = findViewById(R.id.tvPillPausedLabel);
        llActivityCard = findViewById(R.id.llActivityCard);

        findViewById(R.id.tileSend).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, TransferActivity.class));
            }
        });

        findViewById(R.id.tileSafety).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(DashboardActivity.this, ConsoleActivity.class));
            }
        });

        btnToggleBalance.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean hidden = !prefs.getBoolean(KEY_HIDE_BALANCE, false);
                prefs.edit().putBoolean(KEY_HIDE_BALANCE, hidden).apply();
                render();
            }
        });

        SentryUi.bindBottomNav(this, R.id.nav_home);
    }

    @Override
    protected void onResume() {
        super.onResume();
        com.google.android.material.bottomnavigation.BottomNavigationView nav = findViewById(R.id.bottomNav);
        if (nav != null && nav.getSelectedItemId() != R.id.nav_home) {
            nav.setSelectedItemId(R.id.nav_home);
        }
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

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        SentryUi.PhoneState state = SentryUi.stateFor(policy);

        SentryUi.bindTestBanner(testBanner, sdk, null);

        FirebaseUser user = FirebaseRepo.currentUser();
        String fullName = DemoLedger.fullName();
        if ((fullName == null || fullName.trim().isEmpty()) && user != null && user.getDisplayName() != null) {
            fullName = user.getDisplayName();
        }
        String email = user != null && user.getEmail() != null ? user.getEmail() : "";

        tvGreetingSub.setText(SentryUi.greetingPrefix(this));
        tvGreetingName.setText(SentryUi.firstName(fullName, this));
        tvAvatarInitials.setText(SentryUi.initials(fullName, email));

        SentryUi.bindStatusCard(
                statusCard,
                report,
                policy,
                new Runnable() {
                    @Override
                    public void run() {
                        refreshAll();
                        Toast.makeText(DashboardActivity.this, R.string.home_rescan_done, Toast.LENGTH_SHORT).show();
                    }
                },
                new Runnable() {
                    @Override
                    public void run() {
                        startActivity(new Intent(DashboardActivity.this, ConsoleActivity.class));
                    }
                }
        );

        boolean hidden = prefs.getBoolean(KEY_HIDE_BALANCE, false);
        if (state == SentryUi.PhoneState.LOCKED) {
            tvBalance.setText(R.string.home_balance_locked);
            tvBalance.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            btnToggleBalance.setVisibility(View.INVISIBLE);
            btnToggleBalance.setEnabled(false);
        } else {
            tvBalance.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
            btnToggleBalance.setVisibility(View.VISIBLE);
            btnToggleBalance.setEnabled(true);
            if (hidden) {
                tvBalance.setText(R.string.home_balance_masked);
                btnToggleBalance.setImageResource(R.drawable.ic_sb_eye_off);
                btnToggleBalance.setContentDescription(getString(R.string.action_show_balance));
            } else {
                tvBalance.setText(SentryUi.formatNaira(DemoLedger.balance()));
                btnToggleBalance.setImageResource(R.drawable.ic_sb_eye);
                btnToggleBalance.setContentDescription(getString(R.string.action_hide_balance));
            }
        }
        tvAccount.setText(getString(R.string.home_account_format, DemoLedger.customerNumber()));

        if (state == SentryUi.PhoneState.SAFE) {
            tileSendIconBox.setBackgroundResource(R.drawable.bg_icon_tile_blue);
            ivTileSendIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.link)));
            tvTileSendTitle.setTextColor(ContextCompat.getColor(this, R.color.ink));
            pillSendPaused.setVisibility(View.GONE);
        } else {
            boolean locked = state == SentryUi.PhoneState.LOCKED;
            tileSendIconBox.setBackgroundResource(R.drawable.bg_icon_tile_neutral);
            ivTileSendIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.placeholder)));
            tvTileSendTitle.setTextColor(ContextCompat.getColor(this, R.color.muted));
            pillSendPaused.setVisibility(View.VISIBLE);
            pillSendPaused.setBackgroundResource(locked ? R.drawable.bg_pill_danger : R.drawable.bg_pill_warn);
            int pillColor = ContextCompat.getColor(this, locked ? R.color.danger : R.color.warn_points);
            ivPillPausedLock.setImageTintList(ColorStateList.valueOf(pillColor));
            tvPillPausedLabel.setTextColor(pillColor);
            tvPillPausedLabel.setText(locked ? R.string.account_pill_locked : R.string.home_paused_pill);
        }

        renderActivity(state == SentryUi.PhoneState.SAFE);
    }

    private void renderActivity(boolean showEmptySub) {
        llActivityCard.removeAllViews();
        List<DemoLedger.Txn> txns = DemoLedger.recent();

        if (txns.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            int pad = SentryUi.dp(this, 20);
            empty.setPadding(pad, pad, pad, pad);

            TextView title = new TextView(this);
            title.setText(R.string.home_empty_title);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            title.setTextColor(ContextCompat.getColor(this, R.color.ink));
            title.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
            title.setGravity(Gravity.CENTER);
            empty.addView(title);

            if (showEmptySub) {
                TextView sub = new TextView(this);
                sub.setText(R.string.home_empty_sub);
                sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                sub.setTextColor(ContextCompat.getColor(this, R.color.muted));
                sub.setTypeface(ResourcesCompat.getFont(this, R.font.inter_regular));
                sub.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.topMargin = SentryUi.dp(this, 4);
                sub.setLayoutParams(lp);
                empty.addView(sub);
            }

            llActivityCard.addView(empty);
            return;
        }

        int rowPadH = SentryUi.dp(this, 16);
        int rowPadV = SentryUi.dp(this, 14);
        for (int i = 0; i < txns.size(); i++) {
            if (i > 0) {
                View divider = new View(this);
                LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, SentryUi.dp(this, 1));
                divider.setLayoutParams(divLp);
                divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider));
                llActivityCard.addView(divider);
            }
            DemoLedger.Txn txn = txns.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(rowPadH, rowPadV, rowPadH, rowPadV);

            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            leftLp.setMarginEnd(SentryUi.dp(this, 12));
            left.setLayoutParams(leftLp);

            TextView name = new TextView(this);
            name.setText(txn.to);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            name.setTextColor(ContextCompat.getColor(this, R.color.ink));
            name.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
            left.addView(name);

            TextView date = new TextView(this);
            date.setText(DemoLedger.stamp(txn.at));
            date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            date.setTextColor(ContextCompat.getColor(this, R.color.muted));
            date.setTypeface(ResourcesCompat.getFont(this, R.font.inter_regular));
            LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            dateLp.topMargin = SentryUi.dp(this, 2);
            date.setLayoutParams(dateLp);
            left.addView(date);

            TextView amount = new TextView(this);
            amount.setText((txn.outgoing ? "-" : "+") + SentryUi.formatNaira(txn.amountKobo));
            amount.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            amount.setTextColor(ContextCompat.getColor(this, txn.outgoing ? R.color.ink : R.color.safe));
            amount.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));

            row.addView(left);
            row.addView(amount);
            llActivityCard.addView(row);
        }
    }
}
