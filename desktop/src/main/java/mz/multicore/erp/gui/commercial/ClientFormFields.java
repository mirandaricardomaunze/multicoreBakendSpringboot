package mz.multicore.erp.gui.commercial;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.FormField;
import mz.multicore.erp.gui.components.IntegerField;
import mz.multicore.erp.gui.components.MoneyField;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.comercial.dto.ClientDTO;

import javax.swing.*;
import java.math.BigDecimal;

/**
 * Fields and validation of the customer form, separated from the dialog so they are testable.
 * Email is optional (docs/IMPORTACAO_DADOS_SPEC.md §4.1): empty is accepted and sent as {@code null}.
 */
final class ClientFormFields {

    final JTextField nameField;
    final JTextField taxIdField;
    final JTextField emailField;
    final JTextField addressField;
    final IntegerField termsField;
    final MoneyField creditField;

    final FormField nameForm;
    final FormField taxForm;
    final FormField emailForm;
    private final FormField addressForm;
    private final FormField termsForm;
    private final FormField creditForm;

    ClientFormFields(ClientDTO existing) {
        nameField = new JTextField(existing == null ? "" : existing.name());
        taxIdField = new JTextField(existing == null ? "" : existing.taxId());
        emailField = new JTextField(existing == null || existing.email() == null ? "" : existing.email());
        addressField = new JTextField(existing == null || existing.address() == null ? "" : existing.address());
        termsField = new IntegerField(
                String.valueOf(existing == null ? 0 : existing.paymentTermsDays()), 0, 365, "O prazo de pagamento");
        creditField = new MoneyField(existing == null || existing.creditLimit() == null
                ? "" : existing.creditLimit().toPlainString());

        UIHelper.styleTextField(nameField);
        UIHelper.styleTextField(taxIdField);
        UIHelper.styleTextField(emailField);
        UIHelper.styleTextField(addressField);
        UIHelper.installDigitsOnlyFilter(taxIdField, 9);

        nameForm = new FormField("Nome", nameField, true, "Nome completo ou denominação social");
        taxForm = new FormField("NUIT / NIF", taxIdField, true, null);
        emailForm = new FormField("Email", emailField, false, "Opcional.");
        addressForm = new FormField("Endereço", addressField, false, null);
        termsForm = new FormField("Prazo de pagamento (dias)", termsField, false,
                "0 = pronto pagamento. Define o vencimento das faturas futuras deste cliente.");
        creditForm = new FormField("Limite de crédito (MT)", creditField, false,
                "Em branco = sem limite. Zero = não vende a crédito.");
    }

    /** A seller registers the client but never grants credit (2026-12-26): no term or credit fields for it. */
    JPanel form() {
        if (!SignedInUser.canChangeRecords()) {
            return UIHelper.createDialogForm("", nameForm, "", taxForm, "", emailForm, "", addressForm);
        }
        return UIHelper.createDialogForm(
                "", nameForm, "", taxForm, "", emailForm, "", addressForm, "", termsForm, "", creditForm);
    }

    /** Validates all fields (no short-circuit, so all errors are flagged at once). */
    boolean validateAll() {
        return nameForm.validateMinLength(3, "Nome")
                & taxForm.validateNuit()
                & emailForm.validateEmail();
    }

    String name() {
        return nameField.getText().trim();
    }

    String taxId() {
        return taxIdField.getText().trim();
    }

    /** Email without spaces, or {@code null} when the field is empty. */
    String email() {
        String email = emailField.getText().trim();
        return email.isEmpty() ? null : email;
    }

    String address() {
        return addressField.getText().trim();
    }

    int paymentTermsDays() {
        return SignedInUser.canChangeRecords() ? termsField.value() : 0;
    }

    /** Null is unlimited credit, so a seller's client starts with zero (cash payment) instead. */
    BigDecimal creditLimit() {
        return SignedInUser.canChangeRecords() ? creditField.optionalValue() : BigDecimal.ZERO;
    }
}
