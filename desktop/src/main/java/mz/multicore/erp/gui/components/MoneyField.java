package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import javax.swing.JTextField;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Canonical monetary input; accepts a decimal comma or dot. */
public class MoneyField extends JTextField {

    public MoneyField() { this(""); }

    public MoneyField(String value) {
        super(display(value));
        UIHelper.styleTextField(this);
        setHorizontalAlignment(RIGHT);
        getAccessibleContext().setAccessibleDescription("Valor monetário");
    }

    public BigDecimal value() {
        try {
            BigDecimal parsed = new BigDecimal(normalize(getText())).setScale(2, RoundingMode.HALF_UP);
            UIHelper.clearFieldInvalid(this);
            return parsed;
        } catch (RuntimeException ex) {
            String message = "Introduza um valor monetário válido.";
            UIHelper.markFieldInvalid(this, message);
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * Value of an <b>optional</b> monetary field: empty returns {@code null} instead of an error.
     * For cases where "blank" has its own meaning, e.g. a credit limit that is
     * not yet set, which is not the same as a zero limit.
     */
    public BigDecimal optionalValue() {
        String text = getText() == null ? "" : getText().trim();
        if (text.isEmpty()) {
            UIHelper.clearFieldInvalid(this);
            return null;
        }
        return value();
    }

    /** A machine value written in code ("0.00", "1500") shows as people read it: "0,00", "1.500,00". */
    private static String display(String value) {
        if (value == null) return "";
        if (!value.trim().matches("-?\\d+(\\.\\d+)?")) return value;
        return DisplayNumbers.money(new BigDecimal(value.trim()));
    }

    /** Converts typed or displayed text to the {@code BigDecimal} format. */
    public static String normalize(String text) {
        String value = text == null ? "" : text.trim().replace("\u00A0", "").replace(" ", "");
        if (value.isEmpty()) throw new NumberFormatException("empty");
        int comma = value.lastIndexOf(',');
        int dot = value.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            char decimal = comma > dot ? ',' : '.';
            char grouping = decimal == ',' ? '.' : ',';
            value = value.replace(String.valueOf(grouping), "");
            if (decimal == ',') value = value.replace(',', '.');
        } else if (comma >= 0) {
            value = value.replace(',', '.');
        } else if (dot != value.indexOf('.')) {
            value = value.replace(".", "");
        }
        return value;
    }
}
