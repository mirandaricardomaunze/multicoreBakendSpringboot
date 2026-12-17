package mz.multicore.erp.modules.pos.scale;

/**
 * Format of the <b>variable-measure</b> barcode printed by store scales (EAN-13).
 * Grocery scales (meat, cheese, fruit weighed at the counter) print a label whose
 * code is not a manufacturer EAN: it embeds the <b>item (PLU)</b> and the <b>measure</b> (weight
 * or price). The assumed layout, left to right, is:
 *
 * <pre>{@code
 *   [ prefix ][ item (PLU) ][ measure ][ check digit ]   → 13 digits (EAN-13)
 * }</pre>
 *
 * Everything is configurable via {@code retail.scale.*} (see {@link ScaleConfig}); the default values
 * ({@link #defaults()}) cover the common case {@code 2 + 5 + 6 + 1 = 13} with weight in grams.
 */
public class ScaleBarcodeFormat {

    /** Comprimento fixo de um EAN-13. */
    public static final int EAN13_LENGTH = 13;

    private final boolean enabled;
    private final String prefix;
    private final int itemDigits;
    private final int measureDigits;
    private final EmbeddedMeasure embedded;
    private final int weightDivisor;
    private final int priceDivisor;

    public ScaleBarcodeFormat(boolean enabled, String prefix, int itemDigits, int measureDigits,
                              EmbeddedMeasure embedded, int weightDivisor, int priceDivisor) {
        this.enabled = enabled;
        this.prefix = prefix == null ? "" : prefix.trim();
        this.itemDigits = itemDigits;
        this.measureDigits = measureDigits;
        this.embedded = embedded == null ? EmbeddedMeasure.WEIGHT : embedded;
        this.weightDivisor = weightDivisor <= 0 ? 1000 : weightDivisor;
        this.priceDivisor = priceDivisor <= 0 ? 100 : priceDivisor;
    }

    /** Caso comum: prefixo {@code 2}, PLU de 5 dígitos, peso em gramas de 6 dígitos, dígito de controlo. */
    public static ScaleBarcodeFormat defaults() {
        return new ScaleBarcodeFormat(true, "2", 5, 6, EmbeddedMeasure.WEIGHT, 1000, 100);
    }

    /**
     * The format is only usable if it is active, the prefix is made of digits, the fields are
     * positive and the sum {@code prefix + PLU + measure + 1 (check)} is exactly 13.
     * If it is not valid, the parser ignores all codes (fail-safe: everything is treated as a
     * normal barcode).
     */
    public boolean isValid() {
        return enabled
                && !prefix.isEmpty()
                && prefix.chars().allMatch(Character::isDigit)
                && itemDigits > 0
                && measureDigits > 0
                && prefix.length() + itemDigits + measureDigits + 1 == EAN13_LENGTH;
    }

    public boolean isEnabled()          { return enabled; }
    public String getPrefix()           { return prefix; }
    public int getItemDigits()          { return itemDigits; }
    public int getMeasureDigits()       { return measureDigits; }
    public EmbeddedMeasure getEmbedded() { return embedded; }
    public int getWeightDivisor()       { return weightDivisor; }
    public int getPriceDivisor()        { return priceDivisor; }
}
