package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.DateField;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.purchases.dto.SupplierInvoiceInput;

import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;

/**
 * Number, date and due date of the supplier's invoice (decision 2026-12-04). An empty due date is worked out by the
 * server: invoice date + the supplier's payment term.
 */
public final class SupplierInvoiceFields extends JPanel {

    private final JTextField number = new JTextField();
    private final DateField date = new DateField(LocalDate.now());
    private final DateField due = new DateField();

    public SupplierInvoiceFields() {
        super(new GridLayout(1, 3, 6, 0));
        setOpaque(false);
        UIHelper.styleTextField(number);
        number.putClientProperty("JTextField.placeholderText", "Nº da fatura");
        number.setToolTipText("Número da fatura do fornecedor. O mesmo número não pode repetir-se para o mesmo fornecedor.");
        date.setToolTipText("Data da fatura do fornecedor.");
        due.putClientProperty("JTextField.placeholderText", "Vencimento: pelo prazo");
        due.setToolTipText("Vazio = data da fatura + prazo de pagamento do fornecedor.");
        add(number);
        add(date);
        add(due);
    }

    /** What the server needs; a date typed wrongly is refused here instead of being silently ignored. */
    public SupplierInvoiceInput value() {
        return new SupplierInvoiceInput(number.getText().isBlank() ? null : number.getText().trim(),
                optional(date), optional(due));
    }

    public void reset() {
        number.setText("");
        date.setDate(LocalDate.now());
        due.setDate(null);
    }

    private static LocalDate optional(DateField field) {
        return field.getText() == null || field.getText().isBlank() ? null : field.value();
    }
}
