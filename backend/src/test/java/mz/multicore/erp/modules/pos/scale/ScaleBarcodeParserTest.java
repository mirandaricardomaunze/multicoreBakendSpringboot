package mz.multicore.erp.modules.pos.scale;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests of {@link ScaleBarcodeParser} (SB-01..SB-10): pure logic, no Spring.
 * Reference format (defaults): prefix {@code 2} + 5-digit PLU + 6-digit weight (grams) + check digit.
 */
class ScaleBarcodeParserTest {

    private final ScaleBarcodeParser weightParser = new ScaleBarcodeParser(ScaleBarcodeFormat.defaults());

    // SB-01 — etiqueta de peso: "2" + "00042" + "001500"(=1500 g) + "0"
    @Test
    void parsesWeightLabel() {
        Optional<ScaleBarcode> parsed = weightParser.parse("2000420015000");
        assertTrue(parsed.isPresent());
        assertEquals("00042", parsed.get().itemCode());
        assertEquals(1500L, parsed.get().measure());
        assertEquals(0, new BigDecimal("1.500").compareTo(weightParser.weightKg(parsed.get())));
        assertFalse(weightParser.embedsPrice());
    }

    // SB-02 — etiqueta de preço: balança embute o total já calculado (cêntimos ÷ 100)
    @Test
    void parsesPriceLabel() {
        ScaleBarcodeParser priceParser = new ScaleBarcodeParser(new ScaleBarcodeFormat(
                true, "2", 5, 6, EmbeddedMeasure.PRICE, 1000, 100));
        Optional<ScaleBarcode> parsed = priceParser.parse("2000420123500"); // 012350 -> 12350 cêntimos
        assertTrue(parsed.isPresent());
        assertTrue(priceParser.embedsPrice());
        assertEquals(0, new BigDecimal("123.50").compareTo(priceParser.priceMt(parsed.get())));
    }

    // SB-03: a manufacturer EAN (different prefix) is not a scale label
    @Test
    void ignoresNonScaleEan() {
        assertTrue(weightParser.parse("5601234567890").isEmpty());
    }

    // SB-04 — comprimento diferente de 13 é ignorado
    @Test
    void ignoresWrongLength() {
        assertTrue(weightParser.parse("20004200150").isEmpty());
    }

    // SB-05: a non-numeric code is ignored
    @Test
    void ignoresNonNumeric() {
        assertTrue(weightParser.parse("2000420ABC000").isEmpty());
    }

    // SB-06: disabled by configuration: everything is treated as a normal code
    @Test
    void disabledFormatParsesNothing() {
        ScaleBarcodeParser off = new ScaleBarcodeParser(new ScaleBarcodeFormat(
                false, "2", 5, 6, EmbeddedMeasure.WEIGHT, 1000, 100));
        assertTrue(off.parse("2000420015000").isEmpty());
    }

    // SB-07: invalid configuration (fields do not add up to 13) fails safe
    @Test
    void invalidFormatFailsSafe() {
        ScaleBarcodeParser bad = new ScaleBarcodeParser(new ScaleBarcodeFormat(
                true, "2", 5, 5, EmbeddedMeasure.WEIGHT, 1000, 100)); // 1+5+5+1 = 12 ≠ 13
        assertFalse(bad.format().isValid());
        assertTrue(bad.parse("2000420015000").isEmpty());
    }

    // SB-08 — prefixo multi-dígito ("20") + PLU 4 + peso 6 + controlo
    @Test
    void parsesMultiDigitPrefix() {
        ScaleBarcodeParser p = new ScaleBarcodeParser(new ScaleBarcodeFormat(
                true, "20", 4, 6, EmbeddedMeasure.WEIGHT, 1000, 100));
        Optional<ScaleBarcode> parsed = p.parse("2000420015000");
        assertTrue(parsed.isPresent());
        assertEquals("0042", parsed.get().itemCode());
        assertEquals(1500L, parsed.get().measure());
    }

    // SB-09: leading and trailing spaces are tolerated
    @Test
    void trimsWhitespace() {
        assertTrue(weightParser.parse("  2000420015000  ").isPresent());
    }

    // SB-10 — null / vazio devolvem vazio sem rebentar
    @Test
    void handlesNullAndEmpty() {
        assertTrue(weightParser.parse(null).isEmpty());
        assertTrue(weightParser.parse("").isEmpty());
    }
}
