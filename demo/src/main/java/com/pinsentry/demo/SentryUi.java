package com.pinsentry.demo;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.PasswordTransformationMethod;
import android.text.style.StyleSpan;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.RiskSignal;
import com.pinsentry.sdk.SecurityPolicy;

import java.util.Calendar;
import java.util.Locale;

final class SentryUi {

    enum PhoneState {
        SAFE,
        LIMITED,
        LOCKED
    }

    static final class CheckCopy {
        final String problemTitle;
        final String problemSub;
        final String okTitle;

        CheckCopy(String problemTitle, String problemSub, String okTitle) {
            this.problemTitle = problemTitle;
            this.problemSub = problemSub;
            this.okTitle = okTitle;
        }
    }

    private SentryUi() {
    }

    static PhoneState stateFor(SecurityPolicy policy) {
        if (!policy.isNetworkAllowed()) {
            return PhoneState.LOCKED;
        }
        if (!policy.isSensitiveOpsAllowed()) {
            return PhoneState.LIMITED;
        }
        return PhoneState.SAFE;
    }

    static CheckCopy checkCopy(Context context, RiskSignal signal) {
        String key = signal.getKey();
        if ("emulator".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_emulator_prob),
                    context.getString(R.string.check_emulator_sub),
                    context.getString(R.string.check_emulator_ok));
        }
        if ("root".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_root_prob),
                    context.getString(R.string.check_root_sub),
                    context.getString(R.string.check_root_ok));
        }
        if ("debugger".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_debugger_prob),
                    context.getString(R.string.check_debugger_sub),
                    context.getString(R.string.check_debugger_ok));
        }
        if ("hook".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_hook_prob),
                    context.getString(R.string.check_hook_sub),
                    context.getString(R.string.check_hook_ok));
        }
        if ("signature".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_signature_prob),
                    context.getString(R.string.check_signature_sub),
                    context.getString(R.string.check_signature_ok));
        }
        if ("installer".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_installer_prob),
                    context.getString(R.string.check_installer_sub),
                    context.getString(R.string.check_installer_ok));
        }
        if ("devoptions".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_devoptions_prob),
                    context.getString(R.string.check_devoptions_sub),
                    context.getString(R.string.check_devoptions_ok));
        }
        if ("adb".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_adb_prob),
                    context.getString(R.string.check_adb_sub),
                    context.getString(R.string.check_adb_ok));
        }
        if ("proxy".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_proxy_prob),
                    context.getString(R.string.check_proxy_sub),
                    context.getString(R.string.check_proxy_ok));
        }
        if ("vpn".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_vpn_prob),
                    context.getString(R.string.check_vpn_sub),
                    context.getString(R.string.check_vpn_ok));
        }
        if ("lock".equals(key)) {
            return new CheckCopy(
                    context.getString(R.string.check_lock_prob),
                    context.getString(R.string.check_lock_sub),
                    context.getString(R.string.check_lock_ok));
        }
        return new CheckCopy(signal.getLabel(), signal.getDetail(), signal.getLabel());
    }

    static String topFindingLower(Context context, RiskReport report) {
        RiskSignal top = null;
        for (RiskSignal s : report.getSignals()) {
            if (s.isPresent()) {
                if (top == null || s.getWeight() > top.getWeight()) {
                    top = s;
                }
            }
        }
        if (top == null) {
            return null;
        }
        return checkCopy(context, top).problemTitle.toLowerCase(Locale.US);
    }

    static CharSequence boldPrefix(Context context, String prefix, String body) {
        SpannableStringBuilder sb = new SpannableStringBuilder(prefix);
        sb.setSpan(new StyleSpan(Typeface.BOLD), 0, prefix.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.append(body);
        return sb;
    }

    static String formatNaira(long kobo) {
        return "₦" + String.format(Locale.US, "%,.2f", kobo / 100.0);
    }

    static String firstName(String fullName, Context context) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return context.getString(R.string.greeting_default_name);
        }
        String trimmed = fullName.trim();
        String[] parts = trimmed.split("\\s+");
        return parts[0];
    }

    static String initials(String fullName, String email) {
        String source = (fullName != null && !fullName.trim().isEmpty()) ? fullName.trim() : email;
        if (source == null || source.trim().isEmpty()) {
            return "SB";
        }
        String[] parts = source.trim().split("\\s+");
        if (parts.length >= 2 && !parts[0].isEmpty() && !parts[1].isEmpty()) {
            return ("" + parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase(Locale.US);
        }
        String first = parts[0];
        if (first.length() >= 2) {
            return first.substring(0, 2).toUpperCase(Locale.US);
        }
        return first.toUpperCase(Locale.US);
    }

    static String greetingPrefix(Context context) {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) {
            return context.getString(R.string.greeting_morning);
        }
        if (hour < 17) {
            return context.getString(R.string.greeting_afternoon);
        }
        return context.getString(R.string.greeting_evening);
    }

    static String checkedAgo(Context context, long computedAtMs) {
        long diffMs = Math.max(0L, System.currentTimeMillis() - computedAtMs);
        long minutes = diffMs / 60000L;
        if (minutes < 1) {
            return context.getString(R.string.account_checked_now);
        }
        if (minutes == 1) {
            return context.getString(R.string.account_checked_one_min);
        }
        if (minutes < 60) {
            return context.getString(R.string.account_checked_mins, minutes);
        }
        long hours = minutes / 60L;
        return context.getString(R.string.account_checked_hours, hours);
    }

    static boolean isSimulationActive(PinSentry sdk) {
        return !sdk.simulations().isEmpty();
    }

    static void bindTestBanner(View bannerRoot, PinSentry sdk, String customText) {
        if (bannerRoot == null) {
            return;
        }
        TextView tv = bannerRoot.findViewById(R.id.tvTestBannerText);
        if (customText != null) {
            bannerRoot.setVisibility(View.VISIBLE);
            tv.setText(customText);
        } else if (isSimulationActive(sdk)) {
            bannerRoot.setVisibility(View.VISIBLE);
            tv.setText(bannerRoot.getContext().getString(R.string.safety_banner_hacked));
        } else {
            bannerRoot.setVisibility(View.GONE);
        }
    }

    static void bindStatusCard(final View card,
                               final RiskReport report,
                               final SecurityPolicy policy,
                               final Runnable onCheckAgain,
                               final Runnable onOpenSafety) {
        final Context ctx = card.getContext();
        PhoneState state = stateFor(policy);

        View iconCircle = card.findViewById(R.id.statusIconCircle);
        ImageView ivIcon = card.findViewById(R.id.ivStatusIcon);
        TextView tvTitle = card.findViewById(R.id.tvStatusTitle);
        TextView tvSub = card.findViewById(R.id.tvStatusSub);
        ImageView ivChevron = card.findViewById(R.id.ivStatusChevron);
        TextView tvWhy = card.findViewById(R.id.tvStatusWhy);
        View actions = card.findViewById(R.id.statusActions);
        Button btnCheck = card.findViewById(R.id.btnStatusCheckAgain);
        Button btnFix = card.findViewById(R.id.btnStatusHowToFix);

        if (state == PhoneState.SAFE) {
            card.setBackgroundResource(R.drawable.bg_status_safe);
            iconCircle.setBackgroundResource(R.drawable.bg_circle_safe);
            ivIcon.setImageResource(R.drawable.ic_sb_check);
            ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.on_brand)));
            tvTitle.setText(R.string.status_safe_title);
            tvTitle.setTextColor(ContextCompat.getColor(ctx, R.color.safe_text));
            tvSub.setText(R.string.status_safe_sub);
            tvSub.setTextColor(ContextCompat.getColor(ctx, R.color.safe_text));
            ivChevron.setVisibility(View.VISIBLE);
            ivChevron.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.safe_text)));
            tvWhy.setVisibility(View.GONE);
            actions.setVisibility(View.GONE);
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (onOpenSafety != null) onOpenSafety.run();
                }
            });
            return;
        }

        boolean locked = state == PhoneState.LOCKED;
        int textColor = ContextCompat.getColor(ctx, locked ? R.color.danger : R.color.warn_text);
        card.setBackgroundResource(locked ? R.drawable.bg_status_danger : R.drawable.bg_status_warn);
        iconCircle.setBackgroundResource(locked ? R.drawable.bg_circle_danger : R.drawable.bg_circle_warn);
        ivIcon.setImageResource(R.drawable.ic_sb_alert_circle);
        ivIcon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.on_brand)));
        tvTitle.setText(locked ? R.string.status_locked_title : R.string.status_limited_title);
        tvTitle.setTextColor(textColor);
        tvSub.setText(locked ? R.string.status_locked_sub : R.string.status_limited_sub);
        tvSub.setTextColor(textColor);
        ivChevron.setVisibility(View.GONE);

        String reason = topFindingLower(ctx, report);
        if (reason != null) {
            tvWhy.setVisibility(View.VISIBLE);
            tvWhy.setTextColor(textColor);
            tvWhy.setText(boldPrefix(ctx, ctx.getString(R.string.status_why_prefix) + " ", reason + "."));
        } else {
            tvWhy.setVisibility(View.GONE);
        }

        actions.setVisibility(View.VISIBLE);
        btnCheck.setBackgroundResource(locked ? R.drawable.bg_btn_danger_filled : R.drawable.bg_btn_warn_filled);
        btnCheck.setTextColor(ContextCompat.getColor(ctx, R.color.on_brand));
        btnFix.setBackgroundResource(locked ? R.drawable.bg_btn_danger_outline : R.drawable.bg_btn_warn_outline);
        btnFix.setTextColor(textColor);

        btnCheck.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onCheckAgain != null) onCheckAgain.run();
            }
        });
        btnFix.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onOpenSafety != null) onOpenSafety.run();
            }
        });
        card.setOnClickListener(null);
        card.setClickable(false);
        card.setFocusable(false);
    }

    static void bindPasswordToggle(final EditText editText, final ImageButton toggleButton) {
        final boolean[] visible = {false};
        final Typeface inter = ResourcesCompat.getFont(editText.getContext(), R.font.inter_regular);
        toggleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                int start = editText.getSelectionStart();
                int end = editText.getSelectionEnd();
                visible[0] = !visible[0];
                if (visible[0]) {
                    editText.setTransformationMethod(null);
                    toggleButton.setImageResource(R.drawable.ic_sb_eye_off);
                    toggleButton.setContentDescription(editText.getContext().getString(R.string.action_hide_password));
                } else {
                    editText.setTransformationMethod(PasswordTransformationMethod.getInstance());
                    toggleButton.setImageResource(R.drawable.ic_sb_eye);
                    toggleButton.setContentDescription(editText.getContext().getString(R.string.action_show_password));
                }
                if (inter != null) {
                    editText.setTypeface(inter);
                }
                if (start >= 0 && end >= 0) {
                    editText.setSelection(Math.min(start, editText.length()), Math.min(end, editText.length()));
                }
            }
        });
    }

    static void bindBottomNav(final Activity activity, final int selectedId) {
        final BottomNavigationView nav = activity.findViewById(R.id.bottomNav);
        if (nav == null) {
            return;
        }
        nav.setSelectedItemId(selectedId);
        nav.setOnItemSelectedListener(new NavigationBarView.OnItemSelectedListener() {
            @Override
            public boolean onNavigationItemSelected(@NonNull MenuItem item) {
                int id = item.getItemId();
                if (id == selectedId) {
                    return true;
                }
                Intent intent;
                if (id == R.id.nav_home) {
                    intent = new Intent(activity, DashboardActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                } else if (id == R.id.nav_send) {
                    intent = new Intent(activity, TransferActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                } else if (id == R.id.nav_safety) {
                    intent = new Intent(activity, ConsoleActivity.class);
                } else if (id == R.id.nav_account) {
                    intent = new Intent(activity, AccountActivity.class);
                } else {
                    return false;
                }
                activity.startActivity(intent);
                activity.overridePendingTransition(0, 0);
                if (!(activity instanceof DashboardActivity)) {
                    activity.finish();
                }
                return true;
            }
        });
    }

    static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
