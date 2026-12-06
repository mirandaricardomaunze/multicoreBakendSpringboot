package mz.multicore.erp.architecture.format;

/**
 * Durations shown to people: "1 dia", "5 dias", "há 6 anos e 9 meses" — never "dia(s)" nor "2476 dias".
 * See docs/FORMATO_NUMERICO_SPEC.md (FN-13).
 */
public final class DisplayDurations {

    private DisplayDurations() {
    }

    /** "1 dia", "5 dias"; the sign is dropped (the sentence says "há" or "em"). */
    public static String days(long count) {
        long n = Math.abs(count);
        return n + (n == 1 ? " dia" : " dias");
    }

    /** "1 dia útil", "3 dias úteis". */
    public static String workingDays(long count) {
        long n = Math.abs(count);
        return n + (n == 1 ? " dia útil" : " dias úteis");
    }

    /**
     * A long elapsed time in the unit people use: days up to a month, then months, then years and months
     * ("14 dias", "5 meses", "1 ano", "6 anos e 9 meses").
     */
    public static String elapsed(long dayCount) {
        long n = Math.abs(dayCount);
        if (n < 31) return days(n);
        long months = Math.round(n / 30.4375);
        if (months < 12) return months + (months == 1 ? " mês" : " meses");
        long years = months / 12;
        long rest = months % 12;
        String yearText = years + (years == 1 ? " ano" : " anos");
        return rest == 0 ? yearText : yearText + " e " + rest + (rest == 1 ? " mês" : " meses");
    }
}
