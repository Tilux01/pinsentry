package com.pinsentry.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskLevel;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class SignupActivity extends Activity {
    private EditText etFullName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirmPassword;
    private Button btnCreateAccount;
    private TextView tvSignupState;
    private View dotSignupState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_signup);

        etFullName = (EditText) findViewById(R.id.etFullName);
        etEmail = (EditText) findViewById(R.id.etEmail);
        etPassword = (EditText) findViewById(R.id.etPassword);
        etConfirmPassword = (EditText) findViewById(R.id.etConfirmPassword);
        btnCreateAccount = (Button) findViewById(R.id.btnCreateAccount);
        tvSignupState = (TextView) findViewById(R.id.tvSignupState);
        dotSignupState = findViewById(R.id.dotSignupState);

        btnCreateAccount.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attemptSignup();
            }
        });

        View.OnClickListener backToLogin = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        };
        findViewById(R.id.btnBack).setOnClickListener(backToLogin);
        findViewById(R.id.btnGoLogin).setOnClickListener(backToLogin);
        findViewById(R.id.tvSignInLink).setOnClickListener(backToLogin);

        View.OnClickListener openConsole = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(SignupActivity.this, ConsoleActivity.class));
            }
        };
        findViewById(R.id.btnBellConsole).setOnClickListener(openConsole);
        findViewById(R.id.btnSignupConsole).setOnClickListener(openConsole);

        findViewById(R.id.btnBench).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(SignupActivity.this, "Running on-device benchmark...", Toast.LENGTH_SHORT).show();
                Bench.run(SignupActivity.this);
            }
        });

        DockHelper.bind(this, DockHelper.TAB_ACCOUNT, false);
        renderGuard();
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
        boolean networkAllowed = policy.isNetworkAllowed();
        tvSignupState.setText(report.getLevel().display() + " · " + (!networkAllowed ? "Blocked" : (policy.isSensitiveOpsAllowed() ? "Registration open" : "Read-only")));
        tvSignupState.setTextColor(getColor(!networkAllowed ? R.color.danger : (report.getLevel() == RiskLevel.ELEVATED ? R.color.warn : R.color.heroText)));
        if (dotSignupState != null) {
            if (!networkAllowed || report.getLevel() == RiskLevel.COMPROMISED) {
                dotSignupState.setBackgroundResource(R.drawable.dot_danger);
            } else if (report.getLevel() == RiskLevel.ELEVATED) {
                dotSignupState.setBackgroundResource(R.drawable.dot_warn);
            } else {
                dotSignupState.setBackgroundResource(R.drawable.dot_mint);
            }
        }
    }

    private void attemptSignup() {
        final String fullName = etFullName.getText().toString().trim();
        final String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirmPassword.getText().toString();

        if (fullName.length() < 2) {
            etFullName.setError("Enter your full name");
            etFullName.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.setError("Enter a valid email address");
            etEmail.requestFocus();
            return;
        }
        if (password.length() < 6) {
            etPassword.setError("Password must be at least 6 characters");
            etPassword.requestFocus();
            return;
        }
        if (!password.equals(confirm)) {
            etConfirmPassword.setError("Passwords do not match");
            etConfirmPassword.requestFocus();
            return;
        }

        PinSentry sdk = PinSentry.get();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isNetworkAllowed()) {
            sdk.log("AUTH", "SIGN_UP_REFUSED", "policy blocked account creation on a " + sdk.refresh().getLevel().display() + " device");
            refuse(policy);
            return;
        }

        setLoading(true);
        FirebaseRepo.auth().createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                            setLoading(false);
                            String msg = FirebaseRepo.friendlyAuthError(task.getException());
                            PinSentry.get().log("AUTH", "SIGN_UP_FAILED", msg);
                            showAuthError("Unable to create account", msg);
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

    private void setLoading(boolean loading) {
        btnCreateAccount.setEnabled(!loading);
        btnCreateAccount.setText(loading ? "Creating account..." : "Create account");
    }

    private void showAuthError(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void refuse(SecurityPolicy policy) {
        new AlertDialog.Builder(this)
                .setTitle("Registration refused")
                .setMessage("This device failed the integrity policy, so account creation was blocked.\n\nPinning mode: "
                        + policy.getPinningMode().display()
                        + "\nClearing simulated signals in the security console restores access.")
                .setPositiveButton("Open console", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startActivity(new Intent(SignupActivity.this, ConsoleActivity.class));
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }
}
