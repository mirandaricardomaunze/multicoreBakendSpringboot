package mz.multicore.erp.gui.components;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.modules.financeira.dto.TreasuryAccountDTO;
import mz.multicore.erp.modules.financeira.model.TreasuryAccountType;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.List;

/**
 * The fields of every "receive a payment" dialog, built once: method, treasury account (picked from the method: cash
 * goes to a cash account, anything else to the bank), amount and a reference (required for M-Pesa and e-Mola, where
 * the cashier's check of the customer's SMS is the only proof; POS_PRE_PILOTO_SPEC PP-05), above a summary of the
 * document being paid. The invoice-in-debt and the receipt dialogs used to build their own forms, with different
 * fields, order and words (docs/PAGAMENTOS_DIALOGO_SPEC.md, PG-02 to PG-04).
 */
public final class PaymentForm {

    private final List<TreasuryAccountDTO> accounts;
    private final JComboBox<PaymentMethods.Method> method;
    private final JComboBox<String> account = new JComboBox<>();
    private final MoneyField amount;
    private final JTextField reference;

    private PaymentForm(List<TreasuryAccountDTO> accounts, BigDecimal suggested, boolean withReference,
                       PaymentMethods.Method... methods) {
        this.accounts = accounts;
        this.method = new JComboBox<>(methods);
        UIHelper.styleComboBox(method);
        UIHelper.styleComboBox(account);
        for (TreasuryAccountDTO item : accounts) {
            account.addItem(item.name() + " · " + DisplayNumbers.money(item.balance()) + " MT");
        }
        this.amount = new MoneyField(suggested == null ? "0" : suggested.toPlainString());
        this.reference = withReference ? new JTextField() : null;
        if (reference != null) {
            UIHelper.styleTextField(reference);
        }
        method.addActionListener(e -> {
            pickAccountForMethod();
            showReferenceHint();
        });
        pickAccountForMethod();
        showReferenceHint();
    }

    public static PaymentForm create(List<TreasuryAccountDTO> accounts, BigDecimal suggested, boolean withReference,
                                     PaymentMethods.Method... methods) {
        return new PaymentForm(accounts, suggested, withReference, methods);
    }

    /** The summary card on top and the fields below it, two per row. */
    public JPanel panel(JComponent summary) {
        JPanel fields = reference == null
                ? UIHelper.createDialogForm("Método:", method, "Conta de tesouraria:", account, "Valor a receber:", amount)
                : UIHelper.createDialogForm("Método:", method, "Conta de tesouraria:", account,
                        "Valor a receber:", amount, "Referência:", reference);
        JPanel root = new JPanel(new BorderLayout(0, Spacing.MD));
        root.setOpaque(false);
        if (summary != null) root.add(summary, BorderLayout.NORTH);
        root.add(fields, BorderLayout.CENTER);
        return root;
    }

    /** Label over value, side by side, in a quiet card: "Fatura FT-2026/1 · Cliente … · Em dívida 550,00 MT". */
    public static JComponent summary(String... labelsAndValues) {
        ModernPanel card = new ModernPanel(10);
        // Natural widths, left to right: equal columns cut "Consumidor Final" to "Consumidor F…".
        card.setLayout(new javax.swing.BoxLayout(card, javax.swing.BoxLayout.X_AXIS));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(ThemeColors.hairline(), 1, true),
                new EmptyBorder(Spacing.SM, Spacing.MD, Spacing.SM, Spacing.MD)));
        for (int i = 0; i + 1 < labelsAndValues.length; i += 2) {
            JLabel label = new JLabel(labelsAndValues[i]);
            label.setFont(Typography.CAPTION);
            label.setForeground(UIHelper.TEXT_MUTED);
            JLabel value = new JLabel(labelsAndValues[i + 1] == null ? "—" : labelsAndValues[i + 1]);
            value.setFont(Typography.EMPHASIS_BOLD);
            value.setForeground(UIHelper.TEXT_LIGHT);
            JPanel cell = new JPanel(new BorderLayout(0, 2));
            cell.setOpaque(false);
            cell.add(label, BorderLayout.NORTH);
            cell.add(value, BorderLayout.CENTER);
            if (i > 0) card.add(javax.swing.Box.createHorizontalStrut(Spacing.XL));
            card.add(cell);
        }
        card.add(javax.swing.Box.createHorizontalGlue());
        return card;
    }

    public static String money(BigDecimal value) {
        return DisplayNumbers.money(value) + " MT";
    }

    public String methodCode() {
        PaymentMethods.Method selected = (PaymentMethods.Method) method.getSelectedItem();
        return selected == null ? PaymentMethods.Method.CASH.code() : selected.code();
    }

    public Long accountId() {
        int index = account.getSelectedIndex();
        return index < 0 || index >= accounts.size() ? null : accounts.get(index).id();
    }

    /** The amount, refused on the field itself when it is zero or negative. */
    public BigDecimal amount() {
        BigDecimal value = amount.value();
        if (value.signum() <= 0) throw FieldValidationException.of(amount, "O valor a receber deve ser maior que zero.");
        return value;
    }

    /** The reference, or null when empty; refused on the field when M-Pesa or e-Mola is chosen without one. */
    public String referenceOrNull() {
        if (reference == null) return null;
        String text = reference.getText().trim();
        if (text.isEmpty() && isMobileWallet()) {
            throw FieldValidationException.of(reference,
                    "Confira o comprovativo do cliente e indique a referência do pagamento.");
        }
        return text.isEmpty() ? null : text;
    }

    private boolean isMobileWallet() {
        Object selected = method.getSelectedItem();
        return selected == PaymentMethods.Method.MPESA || selected == PaymentMethods.Method.EMOLA;
    }

    private void showReferenceHint() {
        if (reference == null) return;
        reference.putClientProperty("JTextField.placeholderText",
                isMobileWallet() ? "Obrigatória: referência do SMS do cliente" : "Opcional: nº do talão");
        reference.repaint();
    }

    private void pickAccountForMethod() {
        TreasuryAccountType wanted = method.getSelectedItem() == PaymentMethods.Method.CASH
                ? TreasuryAccountType.CASH : TreasuryAccountType.BANK;
        for (int i = 0; i < accounts.size(); i++) {
            if (accounts.get(i).accountType() == wanted) {
                account.setSelectedIndex(i);
                return;
            }
        }
    }
}
