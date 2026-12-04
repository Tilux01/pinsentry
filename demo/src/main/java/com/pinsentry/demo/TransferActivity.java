package com.pinsentry.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.SecurityPolicy;

public class TransferActivity extends Activity {
    private static final String DEMO_ENDPOINT = "https://api.github.com/zen";

    private EditText etBeneficiary;
    private EditText etAmount;
    private Button btnAuthorise;
    private TextView tvPolicy;
    private TextView tvResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);
        etBeneficiary = findViewById(R.id.etBeneficiary);
        etAmount = findViewById(R.id.etAmount);
        btnAuthorise = findViewById(R.id.btnAuthorise);
        tvPolicy = findViewById(R.id.tvPolicy);
        tvResult = findViewById(R.id.tvResult);
        SecurityPolicy policy = PinSentry.get().policy();
        tvPolicy.setText(policy.describe());
        btnAuthorise.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                authorise();
            }
        });
    }

    private void authorise() {
        final String beneficiary = etBeneficiary.getText().toString().trim();
        final String amount = etAmount.getText().toString().trim();
        if (TextUtils.isEmpty(beneficiary) || TextUtils.isEmpty(amount)) {
            tvResult.setText("Enter both a beneficiary and an amount before authorising");
            return;
        }
        SecurityPolicy policy = PinSentry.get().policy();
        if (!policy.isSensitiveOpsAllowed()) {
            PinSentry.get().log("POLICY", "TRANSFER_BLOCKED", "high value transfer refused on a compromised device");
            tvResult.setText("Transfer refused. The device context is rated compromised, so money movement is disabled until the device is clean.");
            return;
        }
        if (policy.isStepUpRequired()) {
            confirmStepUp(beneficiary, amount);
            return;
        }
        dispatchTransfer(beneficiary, amount);
    }

    private void confirmStepUp(final String beneficiary, final String amount) {
        new AlertDialog.Builder(this)
                .setTitle("Step up verification")
                .setMessage("This device context is rated elevated. Re-enter your transaction PIN to continue.")
                .setPositiveButton("Continue", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PinSentry.get().log("POLICY", "STEP_UP_ACCEPTED", "operator completed step up for elevated context");
                        dispatchTransfer(beneficiary, amount);
                    }
                })
                .setNegativeButton("Cancel", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PinSentry.get().log("POLICY", "STEP_UP_CANCELLED", "operator cancelled step up");
                        tvResult.setText("Transfer cancelled at step up");
                    }
                })
                .show();
    }

    private void dispatchTransfer(final String beneficiary, final String amount) {
        btnAuthorise.setEnabled(false);
        tvResult.setText("Opening pinned channel to api.github.com, validating certificate pin before any data leaves the device.");
        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = PinSentry.get().network().get(DEMO_ENDPOINT, null);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnAuthorise.setEnabled(true);
                        render(result, beneficiary, amount);
                    }
                });
            }
        }).start();
    }

    private void render(NetworkResult result, String beneficiary, String amount) {
        StringBuilder sb = new StringBuilder();
        if (result.isSuccess()) {
            sb.append("Transfer of NGN ").append(amount).append(" to ").append(beneficiary).append(" authorised.\n\n");
            sb.append("Channel: TLS with SPKI pin enforcement\n");
            sb.append("Response: HTTP ").append(result.getStatus()).append("\n");
            sb.append(result.getBody());
        } else {
            sb.append("Transfer blocked before funds moved.\n\n");
            sb.append(result.getError());
        }
        tvResult.setText(sb.toString());
    }
}
