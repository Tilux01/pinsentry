package com.pinsentry.demo;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class LoginActivity extends AppCompatActivity {
    private EditText etEmail;
    private EditText etPassword;
    private TextView tvEmailError;
    private TextView tvPasswordError;
    private Button btnSignIn;
    private View testBanner;
    private View loginStatusCard;
    private ImageView ivLoginStatusIcon;
    private TextView tvLoginStatusText;
    private ImageView ivLoginStatusChevron;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.surface));
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.surface));
        setContentView(R.layout.activity_login);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvEmailError = findViewById(R.id.tvEmailError);
        tvPasswordError = findViewById(R.id.tvPasswordError);
        btnSignIn = findViewById(R.id.btnSignIn);
        testBanner = findViewById(R.id.testBanner);
        loginStatusCard = findViewById(R.id.loginStatusCard);
        ivLoginStatusIcon = findViewById(R.id.ivLoginStatusIcon);
        tvLoginStatusText = findViewById(R.id.tvLoginStatusText);
        ivLoginStatusChevron = findViewById(R.id.ivLoginStatusChevron);
        ImageButton btnTogglePassword = findViewById(R.id.btnTogglePassword);

        SentryUi.bindPasswordToggle(etPassword, btnTogglePassword);

        TextView tvCreateLink = findViewById(R.id.tvCreateAccountLink);
        tvCreateLink.setText(buildActionPrompt(
                getString(R.string.login_new_prefix) + " ",
                getString(R.string.action_create_account)));
        tvCreateLink.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this, SignupActivity.class));
            }
        });

        loginStatusCard.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this, ConsoleActivity.class));
            }
        });

        btnSignIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attempt();
            }
        });

        clearErrorOnType(etEmail, tvEmailError);
        clearErrorOnType(etPassword, tvPasswordError);

        renderGuard();
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser existing = FirebaseRepo.currentUser();
        if (existing != null && PinSentry.get().policy().isNetworkAllowed()) {
            openDashboardForUser(existing.getUid());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderGuard();
    }

    private void renderGuard() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        SentryUi.PhoneState state = SentryUi.stateFor(policy);

        SentryUi.bindTestBanner(testBanner, sdk, null);

        if (state == SentryUi.PhoneState.LOCKED) {
            loginStatusCard.setBackgroundResource(R.drawable.bg_status_danger);
            int danger = ContextCompat.getColor(this, R.color.danger);
            ivLoginStatusIcon.setImageResource(R.drawable.ic_sb_alert_circle);
            ivLoginStatusIcon.setImageTintList(ColorStateList.valueOf(danger));
            tvLoginStatusText.setTextColor(danger);
            ivLoginStatusChevron.setImageTintList(ColorStateList.valueOf(danger));
            tvLoginStatusText.setText(SentryUi.boldPrefix(
                    this,
                    getString(R.string.login_status_locked_bold),
                    " " + getString(R.string.login_status_locked_rest)));
            btnSignIn.setEnabled(false);
        } else if (state == SentryUi.PhoneState.LIMITED) {
            loginStatusCard.setBackgroundResource(R.drawable.bg_status_warn);
            int warn = ContextCompat.getColor(this, R.color.warn);
            int warnText = ContextCompat.getColor(this, R.color.warn_text);
            ivLoginStatusIcon.setImageResource(R.drawable.ic_sb_alert_circle);
            ivLoginStatusIcon.setImageTintList(ColorStateList.valueOf(warn));
            tvLoginStatusText.setTextColor(warnText);
            ivLoginStatusChevron.setImageTintList(ColorStateList.valueOf(warnText));
            tvLoginStatusText.setText(SentryUi.boldPrefix(
                    this,
                    getString(R.string.login_status_limited_bold),
                    " " + getString(R.string.login_status_limited_rest)));
            btnSignIn.setEnabled(!isLoading);
        } else {
            loginStatusCard.setBackgroundResource(R.drawable.bg_status_safe_compact);
            int safe = ContextCompat.getColor(this, R.color.safe);
            int safeText = ContextCompat.getColor(this, R.color.safe_text);
            ivLoginStatusIcon.setImageResource(R.drawable.ic_sb_shield_check);
            ivLoginStatusIcon.setImageTintList(ColorStateList.valueOf(safe));
            tvLoginStatusText.setTextColor(safeText);
            ivLoginStatusChevron.setImageTintList(ColorStateList.valueOf(safeText));
            tvLoginStatusText.setText(SentryUi.boldPrefix(
                    this,
                    getString(R.string.login_status_safe_bold),
                    " " + getString(R.string.login_status_safe_rest)));
            btnSignIn.setEnabled(!isLoading);
        }
        // Keep report referenced cleanly
        if (report != null && state != SentryUi.PhoneState.LOCKED && !isLoading) {
            btnSignIn.setText(R.string.action_sign_in);
        }
    }

    private void attempt() {
        clearErrors();
        final String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showFieldError(tvEmailError, getString(R.string.err_email_invalid));
            etEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            showFieldError(tvPasswordError, getString(R.string.err_password_short));
            etPassword.requestFocus();
            return;
        }

        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isNetworkAllowed()) {
            sdk.log("AUTH", "SIGN_IN_REFUSED", "policy blocked sign in on a " + sdk.report().getLevel().display() + " device");
            showFieldError(tvPasswordError, getString(R.string.err_phone_locked_signin));
            renderGuard();
            return;
        }

        setLoading(true);
        FirebaseRepo.auth().signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                            setLoading(false);
                            Exception ex = task.getException();
                            String msg = plainAuthError(ex);
                            PinSentry.get().log("AUTH", "SIGN_IN_FAILED", FirebaseRepo.friendlyAuthError(ex));
                            if (ex instanceof FirebaseAuthException
                                    && "ERROR_INVALID_EMAIL".equals(((FirebaseAuthException) ex).getErrorCode())) {
                                showFieldError(tvEmailError, msg);
                            } else {
                                showFieldError(tvPasswordError, msg);
                            }
                            return;
                        }
                        PinSentry.get().log("AUTH", "SIGN_IN_ACCEPTED", email + " authenticated over a pinned session");
                        openDashboardForUser(task.getResult().getUser().getUid());
                    }
                });
    }

    private String plainAuthError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return getString(R.string.err_no_internet);
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(code)) {
                return getString(R.string.err_email_invalid);
            }
            if ("ERROR_WRONG_PASSWORD".equals(code)
                    || "ERROR_INVALID_CREDENTIAL".equals(code)
                    || "ERROR_USER_NOT_FOUND".equals(code)) {
                return getString(R.string.err_wrong_credentials);
            }
            if ("ERROR_USER_DISABLED".equals(code)) {
                return getString(R.string.err_account_disabled);
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return getString(R.string.err_too_many_attempts);
            }
        }
        return getString(R.string.err_service_unavailable);
    }

    private void openDashboardForUser(String uid) {
        setLoading(true);
        FirebaseRepo.syncUserLedger(uid, new FirebaseRepo.Callback() {
            @Override
            public void onComplete(boolean ok, String error) {
                setLoading(false);
                startActivity(new Intent(LoginActivity.this, DashboardActivity.class));
                finish();
            }
        });
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        boolean locked = SentryUi.stateFor(PinSentry.get().policy()) == SentryUi.PhoneState.LOCKED;
        btnSignIn.setEnabled(!loading && !locked);
        btnSignIn.setText(loading ? R.string.action_signing_in : R.string.action_sign_in);
    }

    private void clearErrors() {
        tvEmailError.setVisibility(View.GONE);
        tvPasswordError.setVisibility(View.GONE);
    }

    private void showFieldError(TextView target, String message) {
        target.setText(message);
        target.setVisibility(View.VISIBLE);
    }

    private void clearErrorOnType(EditText field, final TextView errorView) {
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (errorView.getVisibility() == View.VISIBLE) {
                    errorView.setVisibility(View.GONE);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
    }

    private CharSequence buildActionPrompt(String prefix, String action) {
        SpannableStringBuilder sb = new SpannableStringBuilder(prefix);
        int start = sb.length();
        sb.append(action);
        sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.link)),
                start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return sb;
    }
}
