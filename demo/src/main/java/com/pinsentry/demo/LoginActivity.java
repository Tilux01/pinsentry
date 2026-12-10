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
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskLevel;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class LoginActivity extends Activity {
    private EditText etEmail;
    private EditText etPassword;
    private Button btnSignIn;
    private TextView tvSessionState;
    private View dotSessionState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etEmail = (EditText) findViewById(R.id.etEmail);
        etPassword = (EditText) findViewById(R.id.etPassword);
        btnSignIn = (Button) findViewById(R.id.btnSignIn);
        tvSessionState = (TextView) findViewById(R.id.tvSessionState);
        dotSessionState = findViewById(R.id.dotSessionState);

        btnSignIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attempt();
            }
        });

        findViewById(R.id.btnBench).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Toast.makeText(LoginActivity.this, "Running on-device benchmark...", Toast.LENGTH_SHORT).show();
                Bench.run(LoginActivity.this);
            }
        });

        View.OnClickListener openConsole = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this, ConsoleActivity.class));
            }
        };
        findViewById(R.id.btnBellConsole).setOnClickListener(openConsole);
        findViewById(R.id.btnLoginConsole).setOnClickListener(openConsole);

        View.OnClickListener openSignup = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this, SignupActivity.class));
            }
        };
        findViewById(R.id.btnGoSignup).setOnClickListener(openSignup);
        findViewById(R.id.tvCreateAccountLink).setOnClickListener(openSignup);

        DockHelper.bind(this, DockHelper.TAB_ACCOUNT, false);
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
        boolean networkAllowed = policy.isNetworkAllowed();
        String state = report.getLevel().display() + " · " + (!networkAllowed ? "Blocked" : (policy.isSensitiveOpsAllowed() ? "Synchronized" : "Read-only"));
        tvSessionState.setText(state);
        tvSessionState.setTextColor(getColor(!networkAllowed ? R.color.danger : (report.getLevel() == RiskLevel.ELEVATED ? R.color.warn : R.color.heroText)));
        if (dotSessionState != null) {
            if (!networkAllowed || report.getLevel() == RiskLevel.COMPROMISED) {
                dotSessionState.setBackgroundResource(R.drawable.dot_danger);
            } else if (report.getLevel() == RiskLevel.ELEVATED) {
                dotSessionState.setBackgroundResource(R.drawable.dot_warn);
            } else {
                dotSessionState.setBackgroundResource(R.drawable.dot_mint);
            }
        }
    }

    private void attempt() {
        final String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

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

        PinSentry sdk = PinSentry.get();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isNetworkAllowed()) {
            sdk.log("AUTH", "SIGN_IN_REFUSED", "policy blocked sign in on a " + sdk.refresh().getLevel().display() + " device");
            refuse(policy);
            return;
        }

        setLoading(true);
        FirebaseRepo.auth().signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, new OnCompleteListener<AuthResult>() {
                    @Override
                    public void onComplete(@NonNull Task<AuthResult> task) {
                        if (!task.isSuccessful() || task.getResult() == null || task.getResult().getUser() == null) {
                            setLoading(false);
                            String msg = FirebaseRepo.friendlyAuthError(task.getException());
                            PinSentry.get().log("AUTH", "SIGN_IN_FAILED", msg);
                            showAuthError("Unable to sign in", msg);
                            return;
                        }
                        PinSentry.get().log("AUTH", "SIGN_IN_ACCEPTED", email + " authenticated over a pinned session");
                        openDashboardForUser(task.getResult().getUser().getUid());
                    }
                });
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
        btnSignIn.setEnabled(!loading);
        btnSignIn.setText(loading ? "Signing in..." : "Sign in");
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
                .setTitle("Session refused")
                .setMessage("This device failed the integrity policy, so credentials were not accepted.\n\nPinning mode: "
                        + policy.getPinningMode().display()
                        + "\nClearing the simulated signals in the security console restores access.")
                .setPositiveButton("Open console", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startActivity(new Intent(LoginActivity.this, ConsoleActivity.class));
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }
}
