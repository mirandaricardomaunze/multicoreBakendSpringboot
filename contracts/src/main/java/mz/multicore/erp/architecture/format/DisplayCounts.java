package mz.multicore.erp.architecture.format;

/**
 * Counts shown to people with the right singular or plural: "1 artigo", "3 artigos" — never "3 artigo(s)".
 * See docs/FORMATO_NUMERICO_SPEC.md (FN-13).
 */
public final class DisplayCounts {

    private DisplayCounts() {
    }

    /** "1 artigo", "3 artigos" (thousands grouped: "1.250 artigos"). */
    public static String of(long count, String singular, String plural) {
        return DisplayNumbers.qty(java.math.BigDecimal.valueOf(count)) + " " + word(count, singular, plural);
    }

    /** Only the word, for agreement later in the sentence: "3 vendas " + word(3, "enviada", "enviadas"). */
    public static String word(long count, String singular, String plural) {
        return Math.abs(count) == 1 ? singular : plural;
    }
}
