package com.pinsentry.demo;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.RiskSignal;
import com.pinsentry.sdk.SecurityPolicy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class ConsoleActivity extends AppCompatActivity {
    private static final String TARGET_HOST = "api.github.com";

    private View testBanner;
    private View cardScore;
    private CircularProgressIndicator scoreRing;
    private TextView tvScoreNumber;
    private TextView tvVerdict;
    private TextView tvScoreDesc;

    private View containerNormal;
    private TextView tvFindingsHeading;
    private LinearLayout llProblemRows;
    private View dividerBeforePassed;
    private TextView tvPassedCount;
    private ImageView ivPassedChevron;
    private LinearLayout llPassedRows;

    private View containerHackedTest;
    private LinearLayout llSimRows;
    private TextView tvRealFindingsNote;

    private View containerFakeServer;
    private View fakeResultCircle;
    private ImageView ivFakeResultIcon;
    private TextView tvFakeResultTitle;
    private TextView tvFakeResultSub;
    private TextView tvFakeStep2Sub;
    private TextView tvFakeStep3Circle;
    private TextView tvFakeStep3Title;
    private TextView tvFakeStep3Sub;

    private boolean passedExpanded = false;
    private boolean showingFakeServerResult = false;
    private boolean runningFakeServerTest = false;
    private NetworkResult lastFakeServerResult = null;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_console);

        testBanner = findViewById(R.id.testBanner);
        cardScore = findViewById(R.id.cardScore);
        scoreRing = findViewById(R.id.scoreRing);
        tvScoreNumber = findViewById(R.id.tvScoreNumber);
        tvVerdict = findViewById(R.id.tvVerdict);
        tvScoreDesc = findViewById(R.id.tvScoreDesc);

        containerNormal = findViewById(R.id.containerNormal);
        tvFindingsHeading = findViewById(R.id.tvFindingsHeading);
        llProblemRows = findViewById(R.id.llProblemRows);
        dividerBeforePassed = findViewById(R.id.dividerBeforePassed);
        tvPassedCount = findViewById(R.id.tvPassedCount);
        ivPassedChevron = findViewById(R.id.ivPassedChevron);
        llPassedRows = findViewById(R.id.llPassedRows);

        containerHackedTest = findViewById(R.id.containerHackedTest);
        llSimRows = findViewById(R.id.llSimRows);
        tvRealFindingsNote = findViewById(R.id.tvRealFindingsNote);

        containerFakeServer = findViewById(R.id.containerFakeServer);
        fakeResultCircle = findViewById(R.id.fakeResultCircle);
        ivFakeResultIcon = findViewById(R.id.ivFakeResultIcon);
        tvFakeResultTitle = findViewById(R.id.tvFakeResultTitle);
        tvFakeResultSub = findViewById(R.id.tvFakeResultSub);
        tvFakeStep2Sub = findViewById(R.id.tvFakeStep2Sub);
        tvFakeStep3Circle = findViewById(R.id.tvFakeStep3Circle);
        tvFakeStep3Title = findViewById(R.id.tvFakeStep3Title);
        tvFakeStep3Sub = findViewById(R.id.tvFakeStep3Sub);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        findViewById(R.id.btnRescan).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showingFakeServerResult = false;
                render();
                Toast.makeText(ConsoleActivity.this, R.string.home_rescan_done, Toast.LENGTH_SHORT).show();
            }
        });

        findViewById(R.id.rowPassedHeader).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                passedExpanded = !passedExpanded;
                llPassedRows.setVisibility(passedExpanded ? View.VISIBLE : View.GONE);
                ivPassedChevron.setRotation(passedExpanded ? 90f : 0f);
            }
        });

        findViewById(R.id.btnSimHostile).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.simulate("hook");
                sdk.simulate("root");
                sdk.simulate("debugger");
                sdk.log("CONTEXT", "HOSTILE_SIMULATED", "root, hook and debugger signals forced on for policy demonstration");
                showingFakeServerResult = false;
                render();
            }
        });

        findViewById(R.id.btnSimFakeServer).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runMitmTest();
            }
        });

        findViewById(R.id.btnEndTest).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PinSentry sdk = PinSentry.get();
                sdk.clearSimulations();
                sdk.pins().clearOverrides();
                sdk.log("CONTEXT", "CONTEXT_RESET", "simulated signals and pin overrides cleared");
                showingFakeServerResult = false;
                render();
            }
        });

        findViewById(R.id.btnFakeDone).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showingFakeServerResult = false;
                lastFakeServerResult = null;
                render();
            }
        });

        findViewById(R.id.btnTechDetails).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(ConsoleActivity.this, TechnicalDetailsActivity.class));
            }
        });

        SentryUi.bindBottomNav(this, R.id.nav_safety);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void runMitmTest() {
        if (runningFakeServerTest) {
            return;
        }
        runningFakeServerTest = true;
        Toast.makeText(this, R.string.safety_fake_checking, Toast.LENGTH_SHORT).show();

        final PinSentry sdk = PinSentry.get();
        sdk.pins().pinOverride(TARGET_HOST, new ArrayList<String>(Arrays.asList(
                "0000000000000000000000000000000000000000000000000000000000000000")));
        sdk.log("PIN", "ROGUE_PIN_INJECTED", "attacker style pin substituted for " + TARGET_HOST);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = sdk.network().get("https://" + TARGET_HOST + "/zen", null);
                sdk.pins().clearOverrides();
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        runningFakeServerTest = false;
                        lastFakeServerResult = result;
                        showingFakeServerResult = true;
                        render();
                    }
                });
            }
        }).start();
    }

    private void render() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        SentryUi.PhoneState state = SentryUi.stateFor(policy);

        if (showingFakeServerResult && lastFakeServerResult != null) {
            SentryUi.bindTestBanner(testBanner, sdk, getString(R.string.safety_banner_fake));
            cardScore.setVisibility(View.GONE);
            containerNormal.setVisibility(View.GONE);
            containerHackedTest.setVisibility(View.GONE);
            containerFakeServer.setVisibility(View.VISIBLE);
            renderFakeServerResult(lastFakeServerResult);
            return;
        }

        cardScore.setVisibility(View.VISIBLE);
        containerFakeServer.setVisibility(View.GONE);

        int ringColorRes;
        int verdictRes;
        int descRes;
        if (state == SentryUi.PhoneState.LOCKED) {
            ringColorRes = R.color.danger;
            verdictRes = R.string.safety_verdict_locked;
            descRes = R.string.safety_desc_locked;
        } else if (state == SentryUi.PhoneState.LIMITED) {
            ringColorRes = R.color.warn;
            verdictRes = R.string.safety_verdict_medium;
            descRes = R.string.safety_desc_medium;
        } else {
            ringColorRes = R.color.safe;
            verdictRes = R.string.safety_verdict_low;
            descRes = R.string.safety_desc_low;
        }
        int ringColor = ContextCompat.getColor(this, ringColorRes);
        scoreRing.setIndicatorColor(ringColor);
        scoreRing.setProgressCompat(report.getScore(), false);
        tvScoreNumber.setText(String.valueOf(report.getScore()));
        tvVerdict.setText(verdictRes);
        tvVerdict.setTextColor(ringColor);
        tvScoreDesc.setText(descRes);

        if (SentryUi.isSimulationActive(sdk)) {
            SentryUi.bindTestBanner(testBanner, sdk, getString(R.string.safety_banner_hacked));
            containerNormal.setVisibility(View.GONE);
            containerHackedTest.setVisibility(View.VISIBLE);
            renderHackedMode(sdk, report);
        } else {
            SentryUi.bindTestBanner(testBanner, sdk, null);
            containerHackedTest.setVisibility(View.GONE);
            containerNormal.setVisibility(View.VISIBLE);
            renderNormalMode(report);
        }
    }

    private void renderNormalMode(RiskReport report) {
        List<RiskSignal> problems = new ArrayList<>();
        List<RiskSignal> passed = new ArrayList<>();
        for (RiskSignal s : report.getSignals()) {
            if (s.isPresent()) {
                problems.add(s);
            } else {
                passed.add(s);
            }
        }

        if (problems.isEmpty()) {
            tvFindingsHeading.setVisibility(View.GONE);
            llProblemRows.setVisibility(View.GONE);
            dividerBeforePassed.setVisibility(View.GONE);
        } else {
            tvFindingsHeading.setVisibility(View.VISIBLE);
            tvFindingsHeading.setText(problems.size() == 1
                    ? getString(R.string.safety_findings_one)
                    : getString(R.string.safety_findings_many, problems.size()));
            llProblemRows.setVisibility(View.VISIBLE);
            dividerBeforePassed.setVisibility(View.VISIBLE);
            llProblemRows.removeAllViews();
            for (int i = 0; i < problems.size(); i++) {
                if (i > 0) {
                    llProblemRows.addView(makeDivider());
                }
                llProblemRows.addView(makeFindingRow(problems.get(i), false));
            }
        }

        tvPassedCount.setText(passed.size() == 1
                ? getString(R.string.safety_passed_one)
                : getString(R.string.safety_passed_many, passed.size()));
        llPassedRows.removeAllViews();
        for (int i = 0; i < passed.size(); i++) {
            llPassedRows.addView(makeDivider());
            llPassedRows.addView(makePassedRow(passed.get(i)));
        }
        llPassedRows.setVisibility(passedExpanded ? View.VISIBLE : View.GONE);
        ivPassedChevron.setRotation(passedExpanded ? 90f : 0f);
    }

    private void renderHackedMode(PinSentry sdk, RiskReport report) {
        llSimRows.removeAllViews();
        List<RiskSignal> simSignals = new ArrayList<>();
        int realCount = 0;
        int realPoints = 0;
        for (RiskSignal s : report.getSignals()) {
            if (sdk.isSimulated(s.getKey())) {
                simSignals.add(s);
            } else if (s.isPresent()) {
                realCount++;
                realPoints += s.getWeight();
            }
        }

        // Put highest weight simulated checks first to match mockup (hook +35, root +25, debugger +20)
        java.util.Collections.sort(simSignals, new java.util.Comparator<RiskSignal>() {
            @Override
            public int compare(RiskSignal a, RiskSignal b) {
                return Integer.compare(b.getWeight(), a.getWeight());
            }
        });

        for (int i = 0; i < simSignals.size(); i++) {
            if (i > 0) {
                llSimRows.addView(makeDivider());
            }
            llSimRows.addView(makeFindingRow(simSignals.get(i), true));
        }

        if (realCount > 0) {
            tvRealFindingsNote.setVisibility(View.VISIBLE);
            tvRealFindingsNote.setText(realCount == 1
                    ? getString(R.string.safety_test_real_one, realPoints)
                    : getString(R.string.safety_test_real_many, realCount, realPoints));
        } else {
            tvRealFindingsNote.setVisibility(View.GONE);
        }
    }

    private void renderFakeServerResult(NetworkResult result) {
        boolean blocked = !result.isSuccess();
        if (blocked) {
            int safe = ContextCompat.getColor(this, R.color.safe);
            fakeResultCircle.setBackgroundResource(R.drawable.bg_circle_safe_soft);
            ivFakeResultIcon.setImageResource(R.drawable.ic_sb_shield_check);
            ivFakeResultIcon.setImageTintList(ColorStateList.valueOf(safe));
            tvFakeResultTitle.setText(R.string.safety_fake_blocked_title);
            tvFakeResultTitle.setTextColor(ContextCompat.getColor(this, R.color.ink));
            tvFakeResultSub.setText(R.string.safety_fake_blocked_sub);

            if (result.isPinFailure()) {
                tvFakeStep2Sub.setText(R.string.safety_step2_sub_mismatch);
            } else if (result.isBlocked()) {
                tvFakeStep2Sub.setText(R.string.safety_step2_sub_policy);
            } else {
                tvFakeStep2Sub.setText(R.string.safety_step2_sub_other);
            }
            tvFakeStep3Circle.setBackgroundResource(R.drawable.bg_circle_safe);
            tvFakeStep3Title.setText(R.string.safety_step3_blocked);
            tvFakeStep3Sub.setText(R.string.safety_step3_blocked_sub);
        } else {
            int danger = ContextCompat.getColor(this, R.color.danger);
            fakeResultCircle.setBackgroundResource(R.drawable.bg_circle_danger_soft);
            ivFakeResultIcon.setImageResource(R.drawable.ic_sb_alert_circle);
            ivFakeResultIcon.setImageTintList(ColorStateList.valueOf(danger));
            tvFakeResultTitle.setText(R.string.safety_fake_allowed_title);
            tvFakeResultTitle.setTextColor(danger);
            tvFakeResultSub.setText(R.string.safety_fake_allowed_sub);
            tvFakeStep2Sub.setText(R.string.safety_step2_sub_allowed);
            tvFakeStep3Circle.setBackgroundResource(R.drawable.bg_circle_danger);
            tvFakeStep3Title.setText(R.string.safety_step3_allowed);
            tvFakeStep3Sub.setText(R.string.safety_step3_allowed_sub);
        }
    }

    private View makeFindingRow(RiskSignal signal, boolean dangerStyle) {
        SentryUi.CheckCopy copy = SentryUi.checkCopy(this, signal);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(SentryUi.dp(this, 14), SentryUi.dp(this, 10), SentryUi.dp(this, 14), SentryUi.dp(this, 10));

        FrameLayout badge = new FrameLayout(this);
        int size = SentryUi.dp(this, 32);
        badge.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        badge.setBackgroundResource(dangerStyle ? R.drawable.bg_circle_danger_soft : R.drawable.bg_circle_warn_soft);
        badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

        ImageView icon = new ImageView(this);
        int iconSize = SentryUi.dp(this, 20);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER);
        icon.setLayoutParams(iconLp);
        icon.setImageResource(R.drawable.ic_sb_bang);
        icon.setImageTintList(ColorStateList.valueOf(
                ContextCompat.getColor(this, dangerStyle ? R.color.danger : R.color.warn)));
        badge.addView(icon);
        row.addView(badge);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams colLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        colLp.setMarginStart(SentryUi.dp(this, 12));
        colLp.setMarginEnd(SentryUi.dp(this, 8));
        col.setLayoutParams(colLp);

        TextView title = new TextView(this);
        title.setText(copy.problemTitle);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTextColor(ContextCompat.getColor(this, R.color.ink));
        title.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
        col.addView(title);

        TextView sub = new TextView(this);
        sub.setText(copy.problemSub);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sub.setTextColor(ContextCompat.getColor(this, R.color.muted));
        sub.setTypeface(ResourcesCompat.getFont(this, R.font.inter_regular));
        sub.setLineSpacing(SentryUi.dp(this, 2), 1f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = SentryUi.dp(this, 1);
        sub.setLayoutParams(subLp);
        col.addView(sub);

        row.addView(col);

        TextView points = new TextView(this);
        points.setText("+" + signal.getWeight());
        points.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        points.setTextColor(ContextCompat.getColor(this, dangerStyle ? R.color.danger : R.color.warn_points));
        points.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));
        row.addView(points);

        return row;
    }

    private View makePassedRow(RiskSignal signal) {
        SentryUi.CheckCopy copy = SentryUi.checkCopy(this, signal);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(SentryUi.dp(this, 14), SentryUi.dp(this, 10), SentryUi.dp(this, 14), SentryUi.dp(this, 10));

        ImageView icon = new ImageView(this);
        int size = SentryUi.dp(this, 16);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(size, size);
        iconLp.setMarginStart(SentryUi.dp(this, 8));
        iconLp.setMarginEnd(SentryUi.dp(this, 8));
        icon.setLayoutParams(iconLp);
        icon.setImageResource(R.drawable.ic_sb_check);
        icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.safe)));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(icon);

        TextView title = new TextView(this);
        title.setText(copy.okTitle);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        title.setTextColor(ContextCompat.getColor(this, R.color.ink_2));
        title.setTypeface(ResourcesCompat.getFont(this, R.font.inter_medium));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(SentryUi.dp(this, 12));
        title.setLayoutParams(lp);
        row.addView(title);

        return row;
    }

    private View makeDivider() {
        View divider = new View(this);
        divider.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, SentryUi.dp(this, 1)));
        divider.setBackgroundColor(ContextCompat.getColor(this, R.color.divider));
        return divider;
    }
}
