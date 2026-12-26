package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.client.RecurringContractApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.recurring.dto.RecurringContractDTO;
import mz.multicore.erp.modules.recurring.model.ContractStatus;

import javax.swing.*;
import java.awt.Component;
import java.awt.Window;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/** "Gestão do Contrato": status change along the allowed transitions, and renewal of a final contract. */
final class RecurringContractStatusDialog {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private RecurringContractStatusDialog() {}

    /**
     * Offers only the allowed transitions ({@link ContractStatus#nextStatuses()}). A final contract (expired or
     * cancelled) is offered "Renovar", a new contract filled in from it. Reactivating a suspended contract shows the
     * periods it did not bill; they are billed only if the user ticks the box.
     */
    static void show(Component parent, RecurringContractApiClient client,
                                            RecurringContractDTO selected, InlineFeedbackPanel feedback, Runnable reload) {
        if (selected == null) return;
        Window owner = SwingUtilities.getWindowAncestor(parent);
        ContractStatus current = selected.status() == null ? ContractStatus.ACTIVE : selected.status();
        List<ContractStatus> options = current.nextStatuses();

        if (options.isEmpty()) {
            boolean renew = ModernMessageDialog.confirm(owner, FeedbackType.INFO, "Gestão do Contrato",
                    "O contrato " + selected.contractNumber() + " está " + current.label().toLowerCase()
                            + " e não pode ser reaberto.\n\nPara continuar a faturar este cliente, Renovar cria um contrato novo"
                            + " com as mesmas condições.", "Renovar");
            if (renew && RecurringContractFormDialog.show(parent, client, selected)) {
                if (feedback != null) feedback.show(FeedbackType.SUCCESS, "Contrato " + selected.contractNumber() + " renovado num contrato novo.");
                if (reload != null) reload.run();
            }
            return;
        }

        JComboBox<ContractStatus> statusCombo = UIHelper.createComboBox(options.toArray(new ContractStatus[0]),
                status -> switch (status) {
                    case ACTIVE -> "Reactivar Contrato (Em Vigor)";
                    case SUSPENDED -> "Suspender Contrato";
                    case CANCELLED -> "Cancelar Contrato (definitivo)";
                    default -> status.label();
                });
        JCheckBox billMissed = new JCheckBox();
        billMissed.setOpaque(false);
        billMissed.setForeground(UIHelper.TEXT_LIGHT);
        List<LocalDate> missed = current == ContractStatus.SUSPENDED ? client.missedPeriods(selected.id()) : List.of();
        JPanel form;
        if (missed.isEmpty()) {
            form = UIHelper.createDialogForm("Novo Estado *:", statusCombo);
        } else {
            billMissed.setText("Faturar também " + (missed.size() == 1 ? "o período" : "os " + missed.size() + " períodos")
                    + " em falta (" + missed.stream().map(d -> d.format(DATE)).collect(Collectors.joining(", ")) + ")");
            billMissed.setToolTipText("Por defeito não são faturados: a faturação recomeça no próximo período.");
            form = UIHelper.createDialogForm("Novo Estado *:", statusCombo, "", billMissed);
            Runnable sync = () -> billMissed.setEnabled(statusCombo.getSelectedItem() == ContractStatus.ACTIVE);
            statusCombo.addActionListener(e -> sync.run());
            sync.run();
        }
        ModernFormDialog dialog = new ModernFormDialog(owner, "Gestão do Contrato", "fas-file-contract",
                "Seleccione a acção desejada para o contrato " + selected.contractNumber(), form);
        dialog.setOnSave(() -> {
            ContractStatus newStatus = (ContractStatus) statusCombo.getSelectedItem();
            if (newStatus != null) {
                client.updateStatus(selected.id(), newStatus, newStatus == ContractStatus.ACTIVE && billMissed.isSelected());
            }
        });

        if (dialog.showDialog()) {
            ContractStatus chosen = (ContractStatus) statusCombo.getSelectedItem();
            if (feedback != null) feedback.show(FeedbackType.SUCCESS, "Estado do contrato alterado para " + (chosen != null ? chosen.label() : ""));
            if (reload != null) reload.run();
        }
    }
}
