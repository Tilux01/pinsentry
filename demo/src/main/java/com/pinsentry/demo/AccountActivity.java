package com.pinsentry.demo;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class AccountActivity extends AppCompatActivity {
    private View testBanner;
    private TextView tvAccountInitials;
    private TextView tvAccountName;
    private TextView tvAccountEmail;
    private TextView tvAccountNumber;
    private TextView tvThisPhoneSub;
    private TextView tvPhoneStatusPill;
    private TextView tvSpeedTestSub;
    private TextView tvAppVersion;
    private boolean runningBench = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account);

        testBanner = findViewById(R.id.testBanner);
        tvAccountInitials = findViewById(R.id.tvAccountInitials);
        tvAccountName = findViewById(R.id.tvAccountName);
        tvAccountEmail = findViewById(R.id.tvAccountEmail);
        tvAccountNumber = findViewById(R.id.tvAccountNumber);
        tvThisPhoneSub = findViewById(R.id.tvThisPhoneSub);
        tvPhoneStatusPill = findViewById(R.id.tvPhoneStatusPill);
        tvSpeedTestSub = findViewById(R.id.tvSpeedTestSub);
        tvAppVersion = findViewById(R.id.tvAppVersion);

        tvAppVersion.setText(getString(R.string.account_app_version_sub, BuildConfig.VERSION_NAME));

        findViewById(R.id.rowThisPhone).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(AccountActivity.this, ConsoleActivity.class));
            }
        });

        findViewById(R.id.rowSpeedTest).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runSpeedTest();
            }
        });

        findViewById(R.id.rowTechDetails).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(AccountActivity.this, TechnicalDetailsActivity.class));
            }
        });

        findViewById(R.id.btnSignOut).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                FirebaseRepo.auth().signOut();
                DemoLedger.resetSession();
                PinSentry.get().log("AUTH", "SIGN_OUT", "customer session closed from account screen");
                Intent intent = new Intent(AccountActivity.this, LoginActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            }
        });

        SentryUi.bindBottomNav(this, R.id.nav_account);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.report();
        SecurityPolicy policy = sdk.policy();
        SentryUi.PhoneState state = SentryUi.stateFor(policy);

        SentryUi.bindTestBanner(testBanner, sdk, null);

        FirebaseUser user = FirebaseRepo.currentUser();
        String fullName = DemoLedger.fullName();
        if ((fullName == null || fullName.trim().isEmpty()) && user != null && user.getDisplayName() != null) {
            fullName = user.getDisplayName();
        }
        String displayName = (fullName == null || fullName.trim().isEmpty())
                ? getString(R.string.greeting_default_name)
                : fullName.trim();
        String email = user != null && user.getEmail() != null ? user.getEmail() : "";

        tvAccountInitials.setText(SentryUi.initials(displayName, email));
        tvAccountName.setText(displayName);
        tvAccountEmail.setText(email);
        tvAccountEmail.setVisibility(email.isEmpty() ? View.GONE : View.VISIBLE);
        tvAccountNumber.setText(getString(R.string.home_account_format, DemoLedger.customerNumber()));

        tvThisPhoneSub.setText(SentryUi.checkedAgo(this, report.getComputedAt()));
        if (state == SentryUi.PhoneState.LOCKED) {
            tvPhoneStatusPill.setBackgroundResource(R.drawable.bg_pill_danger);
            tvPhoneStatusPill.setTextColor(ContextCompat.getColor(this, R.color.danger));
            tvPhoneStatusPill.setText(R.string.account_pill_locked);
        } else if (state == SentryUi.PhoneState.LIMITED) {
            tvPhoneStatusPill.setBackgroundResource(R.drawable.bg_pill_warn);
            tvPhoneStatusPill.setTextColor(ContextCompat.getColor(this, R.color.warn_points));
            tvPhoneStatusPill.setText(R.string.account_pill_limited);
        } else {
            tvPhoneStatusPill.setBackgroundResource(R.drawable.bg_pill_safe);
            tvPhoneStatusPill.setTextColor(ContextCompat.getColor(this, R.color.safe_text));
            tvPhoneStatusPill.setText(R.string.account_pill_safe);
        }
    }

    private void runSpeedTest() {
        if (runningBench) {
            return;
        }
        runningBench = true;
        tvSpeedTestSub.setText(R.string.account_speed_running);

        Bench.run(this, new Bench.Listener() {
            @Override
            public void onFinished(final String output) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        runningBench = false;
                        tvSpeedTestSub.setText(R.string.account_speed_test_sub);
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        render();
                        showBenchDialog(output);
                    }
                });
            }
        });
    }

    private void showBenchDialog(String output) {
        ScrollView scroll = new ScrollView(this);
        int pad = SentryUi.dp(this, 20);
        TextView tv = new TextView(this);
        tv.setPadding(pad, pad, pad, pad);
        tv.setTextSize(12);
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink));
        tv.setTypeface(ResourcesCompat.getFont(this, R.font.inter_regular));
        tv.setText(output);
        scroll.addView(tv);

        new AlertDialog.Builder(this)
                .setTitle(R.string.speed_test_results_title)
                .setView(scroll)
                .setPositiveButton(R.string.action_done, null)
                .show();
    }
}
