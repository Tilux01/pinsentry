package com.pinsentry.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class LoginActivity extends Activity {
    private EditText etCustomer;
    private EditText etPasscode;
    private TextView tvSessionState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etCustomer = (EditText) findViewById(R.id.etCustomer);
        etPasscode = (EditText) findViewById(R.id.etPasscode);
        tvSessionState = (TextView) findViewById(R.id.tvSessionState);

        Button signIn = (Button) findViewById(R.id.btnSignIn);
        signIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                attempt();
            }
        });

        Button bench = (Button) findViewById(R.id.btnBench);
        bench.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Bench.run(LoginActivity.this);
            }
        });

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
        String state = report.getLevel().display() + " device, transfer " + (policy.isSensitiveOpsAllowed() ? "permitted" : "blocked");
        tvSessionState.setText(state);
        tvSessionState.setTextColor(getColor(policy.isSensitiveOpsAllowed() ? R.color.text : R.color.danger));
    }

    private void attempt() {
        String digits = etCustomer.getText().toString().replaceAll("[^0-9]", "");
        String passcode = etPasscode.getText().toString().trim();

        if (digits.length() < 10) {
            etCustomer.setError("Enter the 10-digit customer number");
            etCustomer.requestFocus();
            return;
        }
        if (passcode.length() != 4) {
            etPasscode.setError("Passcode is 4 digits");
            etPasscode.requestFocus();
            return;
        }

        PinSentry sdk = PinSentry.get();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isSensitiveOpsAllowed()) {
            sdk.log("AUTH", "SIGN_IN_REFUSED", "policy blocked sign in on a " + sdk.refresh().getLevel().display() + " device");
            refuse(policy);
            return;
        }

        sdk.log("AUTH", "SIGN_IN_ACCEPTED", "customer " + digits.substring(0, 4) + "*** authenticated over a pinned session");
        Intent intent = new Intent(this, DashboardActivity.class);
        intent.putExtra("customer", format(digits));
        startActivity(intent);
        finish();
    }

    private void refuse(SecurityPolicy policy) {
        new AlertDialog.Builder(this)
                .setTitle("Session refused")
                .setMessage("This device failed the integrity policy, so credentials were not accepted.\n\nPinning mode: "
                        + policy.getPinningMode().display()
                        + "\nClearing the simulated signals in the security console restores access.")
                .setPositiveButton("Open console", new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(android.content.DialogInterface dialog, int which) {
                        startActivity(new Intent(LoginActivity.this, ConsoleActivity.class));
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private String format(String digits) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                out.append(' ');
            }
            out.append(digits.charAt(i));
        }
        return out.toString();
    }
}
