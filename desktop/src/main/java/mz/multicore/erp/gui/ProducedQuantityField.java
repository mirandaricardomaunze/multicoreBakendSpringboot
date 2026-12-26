package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.FieldErrors;
import mz.multicore.erp.gui.components.FieldValidationException;
import mz.multicore.erp.gui.components.Spacing;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;

/**
 * Quantity actually produced when a production order is completed: materials are consumed in proportion to it
 * (decision 2026-12-03). Starts at the planned quantity.
 */
final class ProducedQuantityField {

    private final JTextField field;
    private final JPanel row;

    ProducedQuantityField(BigDecimal planned, boolean enabled) {
        field = new JTextField(planned == null ? "" : planned.stripTrailingZeros().toPlainString().replace('.', ','), 10);
        field.setEnabled(enabled);
        row = new JPanel(new BorderLayout(Spacing.SM, 0));
        row.setOpaque(false);
        row.add(new JLabel("Quantidade produzida *:"), BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
    }

    JPanel row() {
        return row;
    }

    /** The quantity typed; refuses (marking the field) anything that is not a number above zero. */
    BigDecimal require() {
        try {
            BigDecimal value = new BigDecimal(field.getText().trim().replace(" ", "").replace(",", "."));
            if (value.signum() > 0) return value;
        } catch (NumberFormatException ignored) {
            // Falls through to the focus below.
        }
        // This dialog is not a ModernFormDialog, so the field is marked here; the caller shows the message too.
        FieldValidationException error = FieldValidationException.of(field, "Indique a quantidade produzida (maior que zero).");
        FieldErrors.showIfField(error);
        throw error;
    }
}
