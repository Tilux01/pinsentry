package com.pinsentry.demo;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

final class FirebaseRepo {
    interface Callback {
        void onComplete(boolean ok, String error);
    }

    private FirebaseRepo() {
    }

    static FirebaseAuth auth() {
        return FirebaseAuth.getInstance();
    }

    static FirebaseFirestore db() {
        return FirebaseFirestore.getInstance();
    }

    static FirebaseUser currentUser() {
        return auth().getCurrentUser();
    }

    static String friendlyAuthError(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "Network unavailable. Check your connection and try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String code = ((FirebaseAuthException) exception).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(code)) {
                return "Please enter a valid email address.";
            }
            if ("ERROR_WRONG_PASSWORD".equals(code)
                    || "ERROR_INVALID_CREDENTIAL".equals(code)
                    || "ERROR_USER_NOT_FOUND".equals(code)) {
                return "Incorrect email or password.";
            }
            if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)) {
                return "An account with this email already exists.";
            }
            if ("ERROR_WEAK_PASSWORD".equals(code)) {
                return "Please choose a stronger password (at least 6 characters).";
            }
            if ("ERROR_USER_DISABLED".equals(code)) {
                return "This account has been disabled.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(code)) {
                return "Too many attempts. Please wait a moment and try again.";
            }
        }
        return "Service temporarily unavailable. Please try again later.";
    }

    static String generateCustomerNumber() {
        int suffix = 100000 + new Random().nextInt(900000);
        return String.format(Locale.US, "4471%06d", suffix);
    }

    static void createUserProfile(final String uid, final String fullName, final String email,
                                  final String customerNumber, final Callback callback) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("uid", uid);
        profile.put("fullName", fullName);
        profile.put("email", email);
        profile.put("customerNumber", customerNumber);
        profile.put("balanceKobo", DemoLedger.OPENING_BALANCE_KOBO);
        profile.put("createdAt", FieldValue.serverTimestamp());

        db().collection("users").document(uid)
                .set(profile)
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(@NonNull Task<Void> task) {
                        if (task.isSuccessful()) {
                            DemoLedger.applyProfile(fullName, customerNumber, DemoLedger.OPENING_BALANCE_KOBO, null);
                            if (callback != null) callback.onComplete(true, null);
                        } else {
                            if (callback != null) callback.onComplete(false, "Sync unavailable");
                        }
                    }
                });
    }

    static void syncUserLedger(final String uid, final Callback callback) {
        final DocumentReference userRef = db().collection("users").document(uid);
        userRef.get().addOnCompleteListener(new OnCompleteListener<DocumentSnapshot>() {
            @Override
            public void onComplete(@NonNull Task<DocumentSnapshot> userTask) {
                if (!userTask.isSuccessful() || userTask.getResult() == null) {
                    if (callback != null) callback.onComplete(false, "Sync unavailable");
                    return;
                }
                DocumentSnapshot doc = userTask.getResult();
                if (!doc.exists()) {
                    FirebaseUser u = currentUser();
                    String fallbackName = u != null && u.getDisplayName() != null ? u.getDisplayName() : "Customer";
                    String fallbackEmail = u != null && u.getEmail() != null ? u.getEmail() : "";
                    createUserProfile(uid, fallbackName, fallbackEmail, generateCustomerNumber(), callback);
                    return;
                }

                final String name = doc.getString("fullName");
                final String cust = doc.getString("customerNumber");
                Long balObj = doc.getLong("balanceKobo");
                final long balance = balObj != null ? balObj : DemoLedger.OPENING_BALANCE_KOBO;

                userRef.collection("transactions")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(20)
                        .get()
                        .addOnCompleteListener(new OnCompleteListener<QuerySnapshot>() {
                            @Override
                            public void onComplete(@NonNull Task<QuerySnapshot> txnTask) {
                                List<DemoLedger.Txn> loaded = new ArrayList<>();
                                if (txnTask.isSuccessful() && txnTask.getResult() != null) {
                                    for (DocumentSnapshot snap : txnTask.getResult().getDocuments()) {
                                        String to = snap.getString("to");
                                        Long amt = snap.getLong("amountKobo");
                                        Boolean out = snap.getBoolean("outgoing");
                                        Timestamp ts = snap.getTimestamp("createdAt");
                                        long at = ts != null ? ts.toDate().getTime() : System.currentTimeMillis();
                                        if (to != null && amt != null) {
                                            loaded.add(new DemoLedger.Txn(to, amt, at, out == null || out));
                                        }
                                    }
                                }
                                DemoLedger.applyProfile(name, cust, balance, loaded);
                                if (callback != null) callback.onComplete(true, null);
                            }
                        });
            }
        });
    }

    static void recordTransfer(final String uid, final String to, final String account,
                               final long amountKobo, final String narration,
                               final String reference, final String channelHost,
                               final Callback callback) {
        long nextBalance = DemoLedger.balance() - amountKobo;
        if (nextBalance < 0) {
            if (callback != null) callback.onComplete(false, "Insufficient balance");
            return;
        }
        DocumentReference userRef = db().collection("users").document(uid);
        DocumentReference txnRef = userRef.collection("transactions").document();

        Map<String, Object> txn = new HashMap<>();
        txn.put("to", to);
        txn.put("account", account);
        txn.put("amountKobo", amountKobo);
        txn.put("narration", narration == null ? "" : narration);
        txn.put("outgoing", true);
        txn.put("reference", reference);
        txn.put("channelHost", channelHost);
        txn.put("createdAt", FieldValue.serverTimestamp());

        WriteBatch batch = db().batch();
        batch.update(userRef, "balanceKobo", nextBalance);
        batch.set(txnRef, txn);
        batch.commit().addOnCompleteListener(new OnCompleteListener<Void>() {
            @Override
            public void onComplete(@NonNull Task<Void> task) {
                if (task.isSuccessful()) {
                    if (callback != null) callback.onComplete(true, null);
                } else {
                    if (callback != null) callback.onComplete(false, "Sync unavailable");
                }
            }
        });
    }
}
