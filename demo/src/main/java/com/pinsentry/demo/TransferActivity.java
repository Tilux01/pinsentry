package com.pinsentry.demo;

import android.content.DialogInterface;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import com.google.firebase.auth.FirebaseUser;
import com.pinsentry.sdk.NetworkResult;
import com.pinsentry.sdk.PinSentry;
import com.pinsentry.sdk.RiskReport;
import com.pinsentry.sdk.SecurityPolicy;

public class TransferActivity extends AppCompatActivity {
    private static final String CHANNEL = "https://api.github.com/zen";
    private static final String CHANNEL_HOST = "api.github.com";

    private View testBanner;
    private View containerForm;
    private View containerPaused;
    private View containerSuccess;

    private TextView tvAvailable;
    private EditText etRecipient;
    private EditText etAccount;
    private EditText etAmount;
    private EditText etNote;
    private View amountContainer;
    private TextView tvRecipientError;
    private TextView tvAccountError;
    private TextView tvAmountError;
    private TextView tvSendFail;
    private Button btnSendMoney;
    private ImageView ivSecureLock;
    private TextView tvSecureFooter;

    private View pausedCard;
    private View pausedIconCircle;
    private TextView tvPausedTitle;
    private TextView tvPausedBody;
    private TextView tvPausedFound;
    private Button btnPausedCheckAgain;
    private Button btnPausedHowToFix;

    private TextView tvSuccessSub;
    private TextView tvSuccessMeta;

    private boolean isSending = false;
    private boolean secureCheckFailed = false;
    private boolean showingSuccess = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_transfer);

        testBanner = findViewById(R.id.testBanner);
        containerForm = findViewById(R.id.containerForm);
        containerPaused = findViewById(R.id.containerPaused);
        containerSuccess = findViewById(R.id.containerSuccess);

        tvAvailable = findViewById(R.id.tvAvailable);
        etRecipient = findViewById(R.id.etRecipient);
        etAccount = findViewById(R.id.etAccount);
        etAmount = findViewById(R.id.etAmount);
        etNote = findViewById(R.id.etNote);
        amountContainer = findViewById(R.id.amountContainer);
        tvRecipientError = findViewById(R.id.tvRecipientError);
        tvAccountError = findViewById(R.id.tvAccountError);
        tvAmountError = findViewById(R.id.tvAmountError);
        tvSendFail = findViewById(R.id.tvSendFail);
        btnSendMoney = findViewById(R.id.btnSendMoney);
        ivSecureLock = findViewById(R.id.ivSecureLock);
        tvSecureFooter = findViewById(R.id.tvSecureFooter);

        pausedCard = findViewById(R.id.pausedCard);
        pausedIconCircle = findViewById(R.id.pausedIconCircle);
        tvPausedTitle = findViewById(R.id.tvPausedTitle);
        tvPausedBody = findViewById(R.id.tvPausedBody);
        tvPausedFound = findViewById(R.id.tvPausedFound);
        btnPausedCheckAgain = findViewById(R.id.btnPausedCheckAgain);
        btnPausedHowToFix = findViewById(R.id.btnPausedHowToFix);

        tvSuccessSub = findViewById(R.id.tvSuccessSub);
        tvSuccessMeta = findViewById(R.id.tvSuccessMeta);

        TextView tvNoteLabel = findViewById(R.id.tvNoteLabel);
        String mainLabel = getString(R.string.send_note_label) + " ";
        String optLabel = getString(R.string.send_note_optional);
        SpannableStringBuilder sb = new SpannableStringBuilder(mainLabel);
        int start = sb.length();
        sb.append(optLabel);
        sb.setSpan(new ForegroundColorSpan(ContextCompat.getColor(this, R.color.muted)),
                start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        sb.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.NORMAL),
                start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tvNoteLabel.setText(sb);
        tvNoteLabel.setTypeface(ResourcesCompat.getFont(this, R.font.inter_semibold));

        etAmount.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override
            public void onFocusChange(View v, boolean hasFocus) {
                amountContainer.setBackgroundResource(hasFocus ? R.drawable.bg_input_focused : R.drawable.bg_input_normal);
            }
        });

        findViewById(R.id.btnBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnSendMoney.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                review();
            }
        });

        btnPausedCheckAgain.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                secureCheckFailed = false;
                renderPolicy();
                Toast.makeText(TransferActivity.this, R.string.home_rescan_done, Toast.LENGTH_SHORT).show();
            }
        });

        btnPausedHowToFix.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(TransferActivity.this, ConsoleActivity.class));
            }
        });

        View.OnClickListener goHome = new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(TransferActivity.this, DashboardActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                overridePendingTransition(0, 0);
                finish();
            }
        };
        findViewById(R.id.btnBackToHome).setOnClickListener(goHome);
        findViewById(R.id.btnSuccessDone).setOnClickListener(goHome);

        clearErrorOnType(etRecipient, tvRecipientError);
        clearErrorOnType(etAccount, tvAccountError);
        clearErrorOnType(etAmount, tvAmountError);

        SentryUi.bindBottomNav(this, R.id.nav_send);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!showingSuccess) {
            renderPolicy();
        }
    }

    private void renderPolicy() {
        PinSentry sdk = PinSentry.get();
        RiskReport report = sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        SentryUi.PhoneState state = SentryUi.stateFor(policy);

        SentryUi.bindTestBanner(testBanner, sdk, null);

        if (showingSuccess) {
            containerForm.setVisibility(View.GONE);
            containerPaused.setVisibility(View.GONE);
            containerSuccess.setVisibility(View.VISIBLE);
            return;
        }

        if (state != SentryUi.PhoneState.SAFE) {
            containerForm.setVisibility(View.GONE);
            containerSuccess.setVisibility(View.GONE);
            containerPaused.setVisibility(View.VISIBLE);

            boolean locked = state == SentryUi.PhoneState.LOCKED;
            int textColor = ContextCompat.getColor(this, locked ? R.color.danger : R.color.warn_text);
            pausedCard.setBackgroundResource(locked ? R.drawable.bg_status_danger : R.drawable.bg_status_warn);
            pausedIconCircle.setBackgroundResource(locked ? R.drawable.bg_circle_danger : R.drawable.bg_circle_warn);
            tvPausedTitle.setText(locked ? R.string.send_locked_title : R.string.send_paused_title);
            tvPausedTitle.setTextColor(textColor);
            tvPausedBody.setText(locked ? R.string.send_locked_body : R.string.send_paused_body);
            tvPausedBody.setTextColor(textColor);

            String reason = SentryUi.topFindingLower(this, report);
            if (reason != null) {
                tvPausedFound.setVisibility(View.VISIBLE);
                tvPausedFound.setTextColor(textColor);
                tvPausedFound.setText(SentryUi.boldPrefix(
                        this, getString(R.string.status_found_prefix) + " ", reason + "."));
            } else {
                tvPausedFound.setVisibility(View.GONE);
            }

            btnPausedCheckAgain.setBackgroundResource(locked ? R.drawable.bg_btn_danger_filled : R.drawable.bg_btn_warn_filled);
            btnPausedHowToFix.setBackgroundResource(locked ? R.drawable.bg_btn_danger_outline : R.drawable.bg_btn_warn_outline);
            btnPausedHowToFix.setTextColor(textColor);
            return;
        }

        containerPaused.setVisibility(View.GONE);
        containerSuccess.setVisibility(View.GONE);
        containerForm.setVisibility(View.VISIBLE);
        tvAvailable.setText(SentryUi.formatNaira(DemoLedger.balance()));

        if (secureCheckFailed) {
            int danger = ContextCompat.getColor(this, R.color.danger);
            ivSecureLock.setImageTintList(ColorStateList.valueOf(danger));
            tvSecureFooter.setTextColor(danger);
            tvSecureFooter.setText(R.string.send_secure_fail);
            btnSendMoney.setEnabled(false);
        } else {
            int muted = ContextCompat.getColor(this, R.color.muted);
            ivSecureLock.setImageTintList(ColorStateList.valueOf(muted));
            tvSecureFooter.setTextColor(muted);
            tvSecureFooter.setText(R.string.send_secure_ok);
            btnSendMoney.setEnabled(!isSending);
        }
    }

    private void review() {
        clearErrors();

        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isSensitiveOpsAllowed()) {
            sdk.log("TRANSFER", "BLOCKED", "Transfer blocked at " + policy.getLevel().name());
            renderPolicy();
            return;
        }

        final String name = etRecipient.getText().toString().trim();
        final String account = etAccount.getText().toString().trim();
        final String rawAmount = etAmount.getText().toString().trim().replace(",", "");
        final String note = etNote.getText().toString().trim();

        if (name.length() < 2) {
            showError(tvRecipientError, getString(R.string.err_recipient_name));
            etRecipient.requestFocus();
            return;
        }
        if (!account.matches("\\d{10}")) {
            showError(tvAccountError, getString(R.string.err_account_number));
            etAccount.requestFocus();
            return;
        }
        long kobo;
        try {
            kobo = Math.round(Double.parseDouble(rawAmount) * 100);
        } catch (Exception e) {
            showError(tvAmountError, getString(R.string.err_amount_empty));
            etAmount.requestFocus();
            return;
        }
        if (kobo <= 0) {
            showError(tvAmountError, getString(R.string.err_amount_empty));
            etAmount.requestFocus();
            return;
        }
        if (kobo > DemoLedger.balance()) {
            showError(tvAmountError, getString(R.string.err_amount_over));
            etAmount.requestFocus();
            return;
        }

        String confirmBody = getString(R.string.send_confirm_body,
                SentryUi.formatNaira(kobo), name, DemoLedger.format(account));
        if (!note.isEmpty()) {
            confirmBody += getString(R.string.send_confirm_note, note);
        }

        final long finalKobo = kobo;
        new AlertDialog.Builder(this)
                .setTitle(R.string.send_confirm_title)
                .setMessage(confirmBody)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.home_action_send, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        execute(name, account, finalKobo, note);
                    }
                })
                .show();
    }

    private void execute(final String name, final String account, final long kobo, final String note) {
        PinSentry sdk = PinSentry.get();
        sdk.refresh();
        SecurityPolicy policy = sdk.policy();
        if (!policy.isSensitiveOpsAllowed()) {
            sdk.log("TRANSFER", "BLOCKED", "Transfer blocked at " + policy.getLevel().name());
            renderPolicy();
            return;
        }

        isSending = true;
        btnSendMoney.setEnabled(false);
        btnSendMoney.setText(R.string.send_sending);
        tvSendFail.setVisibility(View.GONE);

        new Thread(new Runnable() {
            @Override
            public void run() {
                final NetworkResult result = PinSentry.get().network().get(CHANNEL, null);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        isSending = false;
                        btnSendMoney.setText(R.string.home_action_send);

                        if (result.isBlocked()) {
                            renderPolicy();
                            return;
                        }
                        if (result.isPinFailure()) {
                            secureCheckFailed = true;
                            showError(tvSendFail, getString(R.string.send_fail_mismatch));
                            renderPolicy();
                            return;
                        }
                        if (!result.isSuccess()) {
                            btnSendMoney.setEnabled(PinSentry.get().policy().isSensitiveOpsAllowed());
                            showError(tvSendFail, getString(R.string.send_fail_unavailable));
                            return;
                        }

                        final String reference = "PS-" + Long.toString(System.currentTimeMillis(), 36).toUpperCase();
                        FirebaseUser user = FirebaseRepo.currentUser();
                        if (user != null) {
                            FirebaseRepo.recordTransfer(user.getUid(), name, account, kobo, note, reference, CHANNEL_HOST, null);
                        }

                        if (!DemoLedger.debit(kobo, name)) {
                            btnSendMoney.setEnabled(PinSentry.get().policy().isSensitiveOpsAllowed());
                            showError(tvSendFail, getString(R.string.send_fail_balance));
                            return;
                        }

                        PinSentry.get().log("transfer", "authorised", name + " " + DemoLedger.money(kobo));
                        PinSentry.get().events();

                        etRecipient.setText("");
                        etAccount.setText("");
                        etAmount.setText("");
                        etNote.setText("");

                        showingSuccess = true;
                        tvSuccessSub.setText(getString(R.string.send_success_sub, SentryUi.formatNaira(kobo), name));
                        tvSuccessMeta.setText(getString(R.string.send_success_ref, reference)
                                + "\n" + getString(R.string.send_success_balance, SentryUi.formatNaira(DemoLedger.balance())));
                        renderPolicy();
                    }
                });
            }
        }).start();
    }

    private void clearErrors() {
        tvRecipientError.setVisibility(View.GONE);
        tvAccountError.setVisibility(View.GONE);
        tvAmountError.setVisibility(View.GONE);
        tvSendFail.setVisibility(View.GONE);
    }

    private void showError(TextView view, String message) {
        view.setText(message);
        view.setVisibility(View.VISIBLE);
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
}
