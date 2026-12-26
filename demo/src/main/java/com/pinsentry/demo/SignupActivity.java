package com.pinsentry.demo;

import android.content.Intent;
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
import com.google.firebase.auth.UserProfileChangeRequest;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.SecurityPolicy;

public class SignupActivity extends AppCompatActivity {
    private EditText etFullName;
    private EditText etEmail;
    private EditText etPassword;
    private TextView tvNameError;
    private TextView tvEmailError;
    private TextView tvPasswordError;
    private Button btnCreateAccount;
    private View testBanner;
    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(ContextCompat.getColor(this, R.color.surface));
        getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.surface));
        setContentView(R.layout.activity_signup);

        etFullName = findViewById(R.id.etFullName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvNameError = findViewById(R.id.tvNameError);
        tvEmailError = findViewById(R.id.tvEmailError);
        tvPasswordError = findViewById(R.id.tvPasswordError);
        btnCreateAccount = findViewById(R.id.btnCreateAccount);
        testBanner = findViewById(R.id.testBanner);
        ImageButton btnTogglePassword = findViewById(R.id.btnTogglePassword);

        SentryUi.bindPasswordToggle(etPassword, btnTogglePassword);

        View.OnClickListener backToLogin = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        };
        findViewById(R.id.btnBack).setOnClickListener(backToLogin);

        TextView tvSignInLink = findViewById(R.id.tvSignInLink);
        tvSignInLink.setText(buildActionPrompt(
                getString(R.string.signup_have_prefix) + " ",
                getString(R.string.action_sign_in)));
        tvSignInLink.setOnClickListener(backToLogin);

        btnCreateAccount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptSignup();
            }
        });

        clearErrorOnType(etFullName, tvNameError);
        clearErrorOnType(etEmail, tvEmailError);
        clearErrorOnType(etPassword, tvPasswordError);

        renderGuard();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderGuard();
    }

    private void renderGuard() {
        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        SentryUi.bindTestBanner(testBanner, sdk, null);
        boolean locked = SentryUi.stateFor(policy) == SentryUi.PhoneState.LOCKED;
        btnCreateAccount.setEnabled(!locked && !isLoading);
    }

    private void attemptSignup() {
        tvNameError.setVisibility(View.GONE);
        tvEmailError.setVisibility(View.GONE);
        tvPasswordError.setVisibility(View.GONE);

        final String fullName = etFullName.getText().toString().trim();
        final String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        if (fullName.length() < 2) {
            showFieldError(tvNameError, getString(R.string.err_name_short));
            etFullName.requestFocus();
            return;
        }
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
            sdk.log("AUTH", "SIGN_UP_REFUSED", "policy blocked account creation on a " + sdk.report().getLevel().display() + " device");
            showFieldError(tvPasswordError, getString(R.string.status_locked_sub));
            renderGuard();
            return;
        }

        setLoading(true);
        FirebaseRepo.auth().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                            setLoading(false);
                            Exception ex = task.getException();
                            String msg = plainSignupError(ex);
                            PinSentry.get().log("AUTH", "SIGN_UP_FAILED", FirebaseRepo.friendlyAuthError(ex));
                            if (ex instanceof FirebaseAuthException) {
                                String code = ((FirebaseAuthException) ex).getErrorCode();
                                if ("ERROR_INVALID_EMAIL".equals(code) || "ERROR_EMAIL_ALREADY_IN_USE".equals(code)) {
                                    showFieldError(tvEmailError, msg);
                                    return;
                                }
                            }
                            showFieldError(tvPasswordError, msg);
                            return;
                        }

                        final FirebaseUser user = task.getResult().getUser();
                        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                                .setDisplayName(fullName)
                                .build();
                        user.updateProfile(profileUpdate);

                        final String customerNo = FirebaseRepo.generateCustomerNumber();
                        FirebaseRepo.createUserProfile(user.getUid(), fullName, email, customerNo, new FirebaseRepo.Callback() {
                            @Override
                            public void onComplete(boolean ok, String error) {
                                setLoading(false);
                                PinSentry.get().log("AUTH", "SIGN_UP_ACCEPTED", "registered " + email + " with account " + customerNo);
                                if (!ok) {
                                    DemoLedger.applyProfile(fullName, customerNo, DemoLedger.OPENING_BALANCE_KOBO, null);
                                }
                                Intent intent = new Intent(SignupActivity.this, DashboardActivity.class);
                                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                startActivity(intent);
                                finish();
                            }
                        });
                    }
                });
    }

    private String plainSignupError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return getString(R.string.err_no_internet);
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(code)) {
                return getString(R.string.err_email_invalid);
            }
            if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)) {
                return getString(R.string.err_email_in_use);
            }
            if ("ERROR_WEAK_PASSWORD".equals(code)) {
                return getString(R.string.err_password_short);
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return getString(R.string.err_too_many_attempts);
            }
        }
        return getString(R.string.err_service_unavailable);
    }

    private void setLoading(boolean loading) {
        isLoading = loading;
        boolean locked = SentryUi.stateFor(PinSentry.get().policy()) == SentryUi.PhoneState.LOCKED;
        btnCreateAccount.setEnabled(!loading && !locked);
        btnCreateAccount.setText(loading ? R.string.action_creating_account : R.string.action_create_account);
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
