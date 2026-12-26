package mz.multicore.erp.modules.fiscal.service;

import java.math.BigInteger;
import java.util.Comparator;

/** Document numbers in natural order: FT-2026/2 before FT-2026/10, so the series reads in sequence. */
final class SaftDocumentOrder {

    static final Comparator<String> NATURAL = Comparator.nullsLast(SaftDocumentOrder::compare);

    private SaftDocumentOrder() {}

    private static int compare(String a, String b) {
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            char ca = a.charAt(i), cb = b.charAt(j);
            if (Character.isDigit(ca) && Character.isDigit(cb)) {
                int si = i, sj = j;
                while (i < a.length() && Character.isDigit(a.charAt(i))) i++;
                while (j < b.length() && Character.isDigit(b.charAt(j))) j++;
                int byValue = new BigInteger(a.substring(si, i)).compareTo(new BigInteger(b.substring(sj, j)));
                if (byValue != 0) return byValue;
            } else {
                if (ca != cb) return Character.compare(ca, cb);
                i++;
                j++;
            }
        }
        return Integer.compare(a.length() - i, b.length() - j);
    }
}
