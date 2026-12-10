package com.pinsentry.demo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskLevel;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class TransferActivity extends Activity {

    private static final String CHANNEL = "https://api.github.com/zen";

    private EditText etBeneficiary;
    private EditText etAccount;
    private EditText etAmount;
    private EditText etNarration;
    private TextView tvPolicy;
    private TextView tvAvailableHero;
    private TextView tvHostSub;
    private TextView tvTransferBadge;
    private View dotTransferPolicy;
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
        tvAvailableHero = (TextView) findViewById(R.id.tvAvailableHero);
        tvHostSub = (TextView) findViewById(R.id.tvHostSub);
        tvTransferBadge = (TextView) findViewById(R.id.tvTransferBadge);
        dotTransferPolicy = findViewById(R.id.dotTransferPolicy);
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

        findViewById(R.id.btnConsole).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(TransferActivity.this, ConsoleActivity.class));
            }
        });

        btnAuthorise.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                review();
            }
        });

        cardResult.setVisibility(View.GONE);
        DockHelper.bind(this, DockHelper.TAB_SEND, true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderPolicy();
    }

    private void renderPolicy() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        boolean allowed = policy.isSensitiveOpsAllowed();

        tvAvailableHero.setText(DemoLedger.money(DemoLedger.balance()));
        tvHostSub.setText(host() + " · " + policy.getPinningMode().display());

        if (!allowed || report.getLevel() == RiskLevel.COMPROMISED) {
            dotTransferPolicy.setBackgroundResource(R.drawable.dot_danger);
        } else if (report.getLevel() == RiskLevel.ELEVATED) {
            dotTransferPolicy.setBackgroundResource(R.drawable.dot_warn);
        } else {
            dotTransferPolicy.setBackgroundResource(R.drawable.dot_mint);
        }

        if (allowed) {
            tvTransferBadge.setText("Channel verified · " + report.getLevel().display());
            tvTransferBadge.setTextColor(getColor(R.color.heroText));
            tvPolicy.setTextColor(getColor(R.color.muted));
            tvPolicy.setText("Pinning " + policy.getPinningMode().display() + " on " + host() + ". This device passed integrity checks.");
        } else if (policy.isNetworkAllowed()) {
            tvTransferBadge.setText("Read-only · Transfers suspended");
            tvTransferBadge.setTextColor(getColor(R.color.warn));
            tvPolicy.setTextColor(getColor(R.color.danger));
            tvPolicy.setText("Risk level is " + report.getLevel().display() + " (" + report.getScore() + "/100). Balance viewing stays open, but transfers are blocked.");
        } else {
            tvTransferBadge.setText("Transfers suspended");
            tvTransferBadge.setTextColor(getColor(R.color.danger));
            tvPolicy.setTextColor(getColor(R.color.danger));
            tvPolicy.setText("Device is Compromised (" + report.getScore() + "/100). Outbound channels and transfers are blocked.");
        }
        btnAuthorise.setEnabled(allowed);
        btnAuthorise.setAlpha(allowed ? 1f : 0.45f);
    }

    private void review() {
        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isSensitiveOpsAllowed()) {
            sdk.log("TRANSFER", "BLOCKED", "Transfer blocked at " + policy.getLevel().name());
            cardResult.setVisibility(View.VISIBLE);
            fail("Blocked by security policy", "Current risk level is " + policy.getLevel().display() + ". Sensitive transfers are suspended.");
            renderPolicy();
            return;
        }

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
        final String fAccount = account;
        final long fKobo = kobo;
        final String fNote = narration;

        new AlertDialog.Builder(this)
                .setTitle("Confirm transfer")
                .setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Authorise", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        execute(fName, fAccount, fKobo, fNote);
                    }
                })
                .show();
    }

    private void execute(final String name, final String account, final long kobo, final String narration) {
        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isSensitiveOpsAllowed()) {
            sdk.log("TRANSFER", "BLOCKED", "Transfer blocked at " + policy.getLevel().name());
            cardResult.setVisibility(View.VISIBLE);
            fail("Blocked by security policy", "Sensitive transfers are suspended on a " + policy.getLevel().display() + " device.");
            renderPolicy();
            return;
        }
        cardResult.setVisibility(View.VISIBLE);
        ivResultIcon.setImageResource(R.drawable.ic_refresh);
        ivResultIcon.setColorFilter(getColor(R.color.muted));
        tvResultTitle.setTextColor(getColor(R.color.text));
        tvResultTitle.setText("Authorising");
        tvResult.setText("Opening a certificate-pinned channel to " + host() + ".");
        btnAuthorise.setEnabled(false);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = PinSentry.get().network().get(CHANNEL, null);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        btnAuthorise.setEnabled(PinSentry.get().policy().isSensitiveOpsAllowed());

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

                        final String reference = "PS-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase();
                        FirebaseUser user = FirebaseRepo.currentUser();
                        if (user != null) {
                            FirebaseRepo.recordTransfer(user.getUid(), name, account, kobo, narration, reference, host(), null);
                        }

                        if (!DemoLedger.debit(kobo, name)) {
                            fail("Declined", "The available balance changed before settlement, so the debit was rejected.");
                            return;
                        }

                        PinSentry.get().log("transfer", "authorised", name + " " + DemoLedger.money(kobo));
                        PinSentry.get().events();
                        tvAvailableHero.setText(DemoLedger.money(DemoLedger.balance()));

                        ivResultIcon.setImageResource(R.drawable.ic_check);
                        ivResultIcon.setColorFilter(getColor(R.color.accentDim));
                        tvResultTitle.setText("Transfer authorised");
                        tvResultTitle.setTextColor(getColor(R.color.accentDim));
                        tvResult.setText(DemoLedger.money(kobo) + " sent to " + name
                                + "\n\nReference  " + reference
                                + "\nChannel  HTTP " + result.getStatus() + " over pinned TLS"
                                + "\nHost  " + host()
                                + "\nAvailable balance  " + DemoLedger.money(DemoLedger.balance())
                                + (narration.isEmpty() ? "" : "\nNarration  " + narration));

                        etBeneficiary.setText("");
                        etAccount.setText("");
                        etAmount.setText("");
                        etNarration.setText("");
                    }
                });
            }
        }).start();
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
