package com.pinsentry.demo;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class DemoLedger {
    static final long OPENING_BALANCE_KOBO = 148260000L;

    static final class Txn {
        final String to;
        final long amountKobo;
        final long at;
        final boolean outgoing;

        Txn(String to, long amountKobo, long at, boolean outgoing) {
            this.to = to;
            this.amountKobo = amountKobo;
            this.at = at;
            this.outgoing = outgoing;
        }
    }

    private static String fullName = "";
    private static String customerNumber = "4471 0093 2048";
    private static long balanceKobo = OPENING_BALANCE_KOBO;
    private static final List<Txn> txns = new ArrayList<>();

    private DemoLedger() {
    }

    static synchronized void applyProfile(String name, String customer, long balance, List<Txn> loadedTxns) {
        if (name != null && !name.isEmpty()) {
            fullName = name;
        }
        if (customer != null && !customer.isEmpty()) {
            customerNumber = format(customer.replaceAll("[^0-9]", ""));
        }
        balanceKobo = balance;
        txns.clear();
        if (loadedTxns != null) {
            txns.addAll(loadedTxns);
        }
    }

    static synchronized void resetSession() {
        fullName = "";
        customerNumber = "4471 0093 2048";
        balanceKobo = OPENING_BALANCE_KOBO;
        txns.clear();
    }

    static synchronized String fullName() {
        return fullName;
    }

    static synchronized String customerNumber() {
        return customerNumber;
    }

    static synchronized long balance() {
        return balanceKobo;
    }

    static synchronized List<Txn> recent() {
        return new ArrayList<>(txns);
    }

    static synchronized boolean debit(long kobo, String to) {
        if (kobo <= 0 || kobo > balanceKobo) {
            return false;
        }
        balanceKobo -= kobo;
        txns.add(0, new Txn(to, kobo, System.currentTimeMillis(), true));
        return true;
    }

    static String money(long kobo) {
        return "NGN " + String.format(Locale.US, "%,.2f", kobo / 100.0);
    }

    static String format(String digits) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && i % 4 == 0) {
                sb.append(' ');
            }
            sb.append(digits.charAt(i));
        }
        return sb.toString();
    }

    static String stamp(long at) {
        return new SimpleDateFormat("d MMM, HH:mm", Locale.US).format(new Date(at));
    }
}
