package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.purchases.dto.CreateSupplierRequest;
import mz.multicore.erp.modules.purchases.dto.SupplierDTO;

import javax.swing.*;
import java.awt.Window;

/**
 * Diálogo modal ergonómico para registo e edição de fornecedores.
 */
public final class SupplierFormDialog {

    private SupplierFormDialog() {}

    public static void show(ComprasPanel owner, SupplierDTO existing) {
        boolean editing = existing != null;
        JTextField nameField = new JTextField(editing ? existing.name() : "");
        JTextField taxIdField = new JTextField(editing ? existing.taxId() : "");
        JTextField phoneField = new JTextField(editing && existing.phone() != null ? existing.phone() : "");
        JTextField contactField = new JTextField(editing && existing.contactPerson() != null ? existing.contactPerson() : "");
        JTextField emailField = new JTextField(editing && existing.email() != null ? existing.email() : "");
        JTextField addressField = new JTextField(editing && existing.address() != null ? existing.address() : "");
        JTextField termField = new JTextField(String.valueOf(editing ? existing.paymentTermDays() : 30));

        JPanel form = UIHelper.createDialogForm(
                "Nome / Empresa:", nameField,
                "NUIT / NIF (9 dígitos):", taxIdField,
                "Telefone:", phoneField,
                "Pessoa de Contacto:", contactField,
                "Correio Electrónico:", emailField,
                "Endereço:", addressField,
                "Prazo de pagamento (dias):", termField
        );

        Window parent = SwingUtilities.getWindowAncestor(owner);
        ModernFormDialog dlg = new ModernFormDialog(parent, editing ? "Editar Fornecedor" : "Novo Fornecedor",
                editing ? "fas-edit" : "fas-truck", editing ? "Alterar os dados do fornecedor " + existing.name() + "."
                : "Registe um novo fornecedor com NUIT e contactos.", form);
        dlg.setSize(520, 530);
        dlg.setOnSaveAsync(() -> {
            String name = nameField.getText().trim();
            String taxId = taxIdField.getText().trim();
            if (name.isEmpty() || taxId.isEmpty()) {
                throw new RuntimeException("Nome e NUIT/NIF são campos obrigatórios.");
            }
            int term;
            try {
                term = Integer.parseInt(termField.getText().trim());
            } catch (NumberFormatException e) {
                throw new RuntimeException("Indique o prazo de pagamento em dias (ex.: 30).");
            }
            CreateSupplierRequest req = new CreateSupplierRequest(
                    name, taxId,
                    emailField.getText().trim(),
                    addressField.getText().trim(),
                    phoneField.getText().trim(),
                    contactField.getText().trim(),
                    CurrentUserContext.getCurrentCompanyId(), term);
            return () -> editing ? owner.purchaseApiClient.updateSupplier(existing.id(), req)
                    : owner.purchaseApiClient.createSupplier(req);
        });

        if (dlg.showDialog()) {
            owner.showPurchaseSuccess("Fornecedor '" + nameField.getText().trim()
                    + (editing ? "' actualizado." : "' registado."));
            owner.loadSuppliers();
        }
    }
}
