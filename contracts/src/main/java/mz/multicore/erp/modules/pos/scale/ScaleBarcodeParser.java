package mz.multicore.erp.modules.pos.scale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Reads scale labels (variable-measure barcode) according to a {@link ScaleBarcodeFormat}.
 * <b>Pure</b> logic (no Spring, no IO), directly testable; the bean is built in
 * {@link ScaleConfig} from {@code retail.scale.*}.
 *
 * <p>Flow at the POS: {@link #parse(String)}; if present, it is a scale label. The
 * item is resolved by {@code itemCode} (PLU) and the quantity in kilos is calculated with {@link #weightKg} or,
 * when the scale embeds the price, with {@link #priceMt} (the POS derives weight = price ÷ price/kg).
 */
public class ScaleBarcodeParser {

    private final ScaleBarcodeFormat format;

    public ScaleBarcodeParser(ScaleBarcodeFormat format) {
        this.format = format == null ? ScaleBarcodeFormat.defaults() : format;
    }

    public ScaleBarcodeFormat format() {
        return format;
    }

    /** true when the scale prints the already-calculated <b>price</b> (instead of the weight). */
    public boolean embedsPrice() {
        return format.getEmbedded() == EmbeddedMeasure.PRICE;
    }

    /**
     * Interprets {@code raw} as a scale label. Returns empty when it is <b>not</b> a variable-measure
     * label (length ≠ 13, non-numeric, different prefix, or invalid format); in that
     * case the caller should follow the normal barcode path.
     */
    public Optional<ScaleBarcode> parse(String raw) {
        if (!format.isValid() || raw == null) {
            return Optional.empty();
        }
        String code = raw.trim();
        if (code.length() != ScaleBarcodeFormat.EAN13_LENGTH) {
            return Optional.empty();
        }
        if (!code.chars().allMatch(Character::isDigit)) {
            return Optional.empty();
        }
        if (!code.startsWith(format.getPrefix())) {
            return Optional.empty();
        }
        int start = format.getPrefix().length();
        int measureStart = start + format.getItemDigits();
        String itemCode = code.substring(start, measureStart);
        String measureStr = code.substring(measureStart, measureStart + format.getMeasureDigits());
        long measure;
        try {
            measure = Long.parseLong(measureStr);
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
        return Optional.of(new ScaleBarcode(itemCode, measure));
    }

    /** Peso em quilos embutido na etiqueta (medida ÷ divisor de peso; ex.: gramas ÷ 1000). */
    public BigDecimal weightKg(ScaleBarcode barcode) {
        return BigDecimal.valueOf(barcode.measure())
                .divide(BigDecimal.valueOf(format.getWeightDivisor()), 3, RoundingMode.HALF_UP);
    }

    /** Preço total (MT) embutido na etiqueta (medida ÷ divisor de preço; ex.: cêntimos ÷ 100). */
    public BigDecimal priceMt(ScaleBarcode barcode) {
        return BigDecimal.valueOf(barcode.measure())
                .divide(BigDecimal.valueOf(format.getPriceDivisor()), 2, RoundingMode.HALF_UP);
    }
}
