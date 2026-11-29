package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import javax.swing.JTextField;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Input monetário canónico; aceita vírgula ou ponto decimal. */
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
     * Valor de um campo monetário <b>opcional</b>: vazio devolve {@code null} em vez de erro.
     * Para casos em que "em branco" tem significado próprio — ex.: limite de crédito por
     * definir, que não é o mesmo que limite zero.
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

    /** Converte texto digitado ou mostrado para o formato de {@code BigDecimal}. */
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
