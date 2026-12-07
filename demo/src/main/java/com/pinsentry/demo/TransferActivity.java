package com.pinsentry.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.SecurityPolicy;

public class TransferActivity extends Activity {

    private static final String CHANNEL = "https://api.github.com/zen";

    private EditText etBeneficiary;
    private EditText etAccount;
    private EditText etAmount;
    private EditText etNarration;
    private TextView tvPolicy;
    private View cardResult;
    private ImageView ivResultIcon;
    private TextView tvResultTitle;
    private TextView tvResult;
    private Button btnAuthorise;

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setContentView(R.layout.activity_transfer);

        etBeneficiary = (EditText) findViewById(R.id.etBeneficiary);
        etAccount = (EditText) findViewById(R.id.etAccount);
        etAmount = (EditText) findViewById(R.id.etAmount);
        etNarration = (EditText) findViewById(R.id.etNarration);
        tvPolicy = (TextView) findViewById(R.id.tvPolicy);
        cardResult = findViewById(R.id.cardResult);
        ivResultIcon = (ImageView) findViewById(R.id.ivResultIcon);
        tvResultTitle = (TextView) findViewById(R.id.tvResultTitle);
        tvResult = (TextView) findViewById(R.id.tvResult);
        btnAuthorise = (Button) findViewById(R.id.btnAuthorise);

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnAuthorise.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                review();
            }
        });

        cardResult.setVisibility(View.GONE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderPolicy();
    }

    private void renderPolicy() {
        SecurityPolicy policy = PinSentry.get().policy();
        boolean allowed = policy.isSensitiveOpsAllowed();
        if (allowed) {
            tvPolicy.setTextColor(getColor(R.color.muted));
            tvPolicy.setText("Pinning " + policy.getPinningMode().display() + " on " + host() + ". This device passed every integrity check.");
        } else {
            tvPolicy.setTextColor(getColor(R.color.danger));
            tvPolicy.setText("Transfers are suspended. The SDK flagged this device, so the pinned channel will refuse to open.");
        }
        btnAuthorise.setEnabled(allowed);
        btnAuthorise.setAlpha(allowed ? 1f : 0.45f);
    }

    private void review() {
        String name = etBeneficiary.getText().toString().trim();
        String account = etAccount.getText().toString().trim();
        String amount = etAmount.getText().toString().trim().replace(",", "");
        String narration = etNarration.getText().toString().trim();

        if (name.length() < 2) {
            etBeneficiary.setError("Enter the beneficiary name");
            etBeneficiary.requestFocus();
            return;
        }
        if (!account.matches("\\d{10}")) {
            etAccount.setError("Account number must be 10 digits");
            etAccount.requestFocus();
            return;
        }
        long kobo;
        try {
            kobo = Math.round(Double.parseDouble(amount) * 100);
        } catch (Exception e) {
            etAmount.setError("Enter an amount, for example 25000");
            etAmount.requestFocus();
            return;
        }
        if (kobo <= 0) {
            etAmount.setError("Amount must be greater than zero");
            etAmount.requestFocus();
            return;
        }
        if (kobo > DemoLedger.balance()) {
            etAmount.setError("Amount exceeds available balance of " + DemoLedger.money(DemoLedger.balance()));
            etAmount.requestFocus();
            return;
        }

        String message = DemoLedger.money(kobo)
                + "\n\nTo  " + name
                + "\nAccount  " + DemoLedger.format(account)
                + "\nChannel  " + host()
                + "\nPinning  " + PinSentry.get().policy().getPinningMode().display()
                + (narration.isEmpty() ? "" : "\nNarration  " + narration);

        final String fName = name;
        final long fKobo = kobo;
        final String fNote = narration;

        new AlertDialog.Builder(this)
                .setTitle("Confirm transfer")
                .setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Authorise", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        execute(fName, fKobo, fNote);
                    }
                })
                .show();
    }

    private void execute(String name, long kobo, String narration) {
        cardResult.setVisibility(View.VISIBLE);
        ivResultIcon.setImageResource(R.drawable.ic_refresh);
        ivResultIcon.setColorFilter(getColor(R.color.muted));
        tvResultTitle.setTextColor(getColor(R.color.text));
        tvResultTitle.setText("Authorising");
        tvResult.setText("Opening a certificate-pinned channel to " + host() + ".");

        NetworkResult result = PinSentry.get().network().get(CHANNEL, null);

        if (result.isBlocked()) {
            fail("Blocked by security policy", "The SDK refused to open the channel before any credentials left the device.\n\n" + detail(result.getError()));
            return;
        }
        if (result.isPinFailure()) {
            fail("Certificate pin mismatch", "The certificate presented by the host is not in the pinned set. The transfer was aborted.\n\n" + detail(result.getError()));
            return;
        }
        if (!result.isSuccess()) {
            fail("Channel unavailable", "The pinned endpoint could not be reached, so nothing was sent.\n\n" + detail(result.getError()));
            return;
        }
        if (!DemoLedger.debit(kobo, name)) {
            fail("Declined", "The available balance changed before settlement, so the debit was rejected.");
            return;
        }

        PinSentry.get().log("transfer", "authorised", name + " " + DemoLedger.money(kobo));
        PinSentry.get().events();

        ivResultIcon.setImageResource(R.drawable.ic_check);
        ivResultIcon.setColorFilter(getColor(R.color.accent));
        tvResultTitle.setText("Transfer authorised");
        tvResultTitle.setTextColor(getColor(R.color.accent));
        tvResult.setText(DemoLedger.money(kobo) + " sent to " + name
                + "\n\nReference  PS-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase()
                + "\nChannel  HTTP " + result.getStatus() + " over pinned TLS"
                + "\nHost  " + host()
                + "\nAvailable balance  " + DemoLedger.money(DemoLedger.balance())
                + (narration.isEmpty() ? "" : "\nNarration  " + narration));

        etBeneficiary.setText("");
        etAccount.setText("");
        etAmount.setText("");
        etNarration.setText("");
    }

    private void fail(String title, String message) {
        ivResultIcon.setImageResource(R.drawable.ic_alert);
        ivResultIcon.setColorFilter(getColor(R.color.danger));
        tvResultTitle.setTextColor(getColor(R.color.danger));
        tvResultTitle.setText(title);
        tvResult.setText(message);
    }

    private String detail(String error) {
        return error == null ? "No further detail was reported." : error;
    }

    private String host() {
        try {
            return new java.net.URI(CHANNEL).getHost();
        } catch (Exception e) {
            return CHANNEL;
        }
    }
}
