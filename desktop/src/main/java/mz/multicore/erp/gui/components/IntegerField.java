package mz.multicore.erp.gui.components;

import javax.swing.JTextField;

/**
 * Canonical integer input (term days, page sizes, counts).
 * Same contract as {@link QuantityField}: {@code value()} validates, flags the error inline and
 * throws {@link IllegalArgumentException} with the message to show the user.
 */
public class IntegerField extends JTextField {

    private final int min;
    private final int max;
    private final String description;

    public IntegerField(String value, int min, int max, String description) {
        super(value == null ? "" : value);
        this.min = min;
        this.max = max;
        this.description = description;
        UIHelper.styleTextField(this);
        setHorizontalAlignment(RIGHT);
        getAccessibleContext().setAccessibleDescription(description);
    }

    /** Entered value; an empty field counts as {@code min} (the domain default). */
    public int value() {
        String text = getText() == null ? "" : getText().trim();
        if (text.isEmpty()) {
            UIHelper.clearFieldInvalid(this);
            return min;
        }
        try {
            int parsed = Integer.parseInt(text);
            if (parsed < min || parsed > max) {
                throw new IllegalArgumentException(description + " deve estar entre " + min + " e " + max + ".");
            }
            UIHelper.clearFieldInvalid(this);
            return parsed;
        } catch (NumberFormatException ex) {
            String message = "Introduza um número inteiro válido.";
            UIHelper.markFieldInvalid(this, message);
            throw new IllegalArgumentException(message);
        } catch (IllegalArgumentException ex) {
            UIHelper.markFieldInvalid(this, ex.getMessage());
            throw ex;
        }
    }
}
