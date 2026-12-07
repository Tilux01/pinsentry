package com.pinsentry.demo;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

final class DemoLedger {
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

    private static long balanceKobo = 148260000L;
    private static final List<Txn> txns = new ArrayList<>();

    private DemoLedger() {
    }

    static long balance() {
        return balanceKobo;
    }

    static List<Txn> recent() {
        return new ArrayList<>(txns);
    }

    static boolean debit(long kobo, String to) {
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
