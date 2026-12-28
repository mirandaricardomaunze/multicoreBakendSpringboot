package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.pricing.DiscountPercent;

import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import java.math.BigDecimal;

/**
 * Discount percentage field (docs/DESCONTOS_SPEC.md): only digits and a decimal separator can be typed, so a minus
 * sign never gets in, and {@link #value()} refuses more than 100%.
 */
public class DiscountField extends DecimalField {

    public DiscountField(String value) {
        super("", 2, false);
        ((AbstractDocument) getDocument()).setDocumentFilter(new DigitsOnly());
        setText(value == null ? "0" : value);
    }

    @Override
    public BigDecimal value() {
        BigDecimal parsed = super.value();
        if (!DiscountPercent.isValid(parsed)) {
            UIHelper.markFieldInvalid(this, DiscountPercent.OUT_OF_RANGE);
            throw new IllegalArgumentException(DiscountPercent.OUT_OF_RANGE);
        }
        return parsed;
    }

    /** Drops everything but digits, '.' and ',' from typed or pasted text. */
    private static final class DigitsOnly extends DocumentFilter {

        @Override
        public void insertString(FilterBypass bypass, int offset, String text, AttributeSet attributes)
                throws BadLocationException {
            super.insertString(bypass, offset, keep(text), attributes);
        }

        @Override
        public void replace(FilterBypass bypass, int offset, int length, String text, AttributeSet attributes)
                throws BadLocationException {
            super.replace(bypass, offset, length, keep(text), attributes);
        }

        private static String keep(String text) {
            return text == null ? null : text.replaceAll("[^0-9.,]", "");
        }
    }
}
