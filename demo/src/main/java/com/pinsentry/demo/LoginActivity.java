package com.pinsentry.demo;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;

public class LoginActivity extends Activity {
    private EditText etCustomer;
    private EditText etPasscode;
    private TextView tvSessionState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);
        etCustomer = findViewById(R.id.etCustomer);
        etPasscode = findViewById(R.id.etPasscode);
        tvSessionState = findViewById(R.id.tvSessionState);
        if (getIntent() != null && getIntent().getBooleanExtra("bench", false)) {
            Bench.run(this);
        }
        Button btnSignIn = findViewById(R.id.btnSignIn);
        btnSignIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                signIn();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        RiskReport report = PinSentry.get().refresh();
        tvSessionState.setText("Guard state: " + report.getLevel().display() + " (score " + report.getScore() + ")");
    }

    private void signIn() {
        String customer = etCustomer.getText().toString().trim();
        String passcode = etPasscode.getText().toString().trim();
        if (TextUtils.isEmpty(customer) || passcode.length() < 4) {
            Toast.makeText(this, "Enter your customer number and a four digit passcode", Toast.LENGTH_SHORT).show();
            return;
        }
        PinSentry.get().log("AUTH", "LOGIN_ATTEMPT", "customer " + customer + " from " + getPackageName());
        startActivity(new Intent(this, DashboardActivity.class));
    }
}
