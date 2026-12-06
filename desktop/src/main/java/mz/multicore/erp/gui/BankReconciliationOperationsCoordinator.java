package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernMessageDialog;
import mz.multicore.erp.gui.components.PrintPreviewDialog;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.financeira.dto.BankStatementDTO;
import mz.multicore.erp.modules.financeira.dto.BankStatementItemDTO;
import mz.multicore.erp.modules.financeira.model.BankReconciliationStatus;
import mz.multicore.erp.modules.financeira.model.BankStatementItemStatus;

import javax.swing.*;
import java.math.BigDecimal;

/**
 * Coordenador das operações centrais de reconciliação:
 * auto-match, anulação de vínculos, fecho de extracto e exportação PDF.
 */
final class BankReconciliationOperationsCoordinator {

    private BankReconciliationOperationsCoordinator() {}

    static void performAutoMatch(BankReconciliationPanel owner) {
        BankStatementDTO st = (BankStatementDTO) owner.statementCombo.getSelectedItem();
        if (st == null) {
            owner.showNotice(FeedbackType.WARNING, "Selecção necessária", "Seleccione um extracto para auto-conciliar.");
            return;
        }

        UIHelper.loadAsync(owner,
                () -> owner.apiClient.autoMatch(st.id()),
                res -> {
                    Object count = res != null ? res.get("matchedCount") : 0;
                    ToastManager.success(owner, "Auto-conciliação concluída: " + count + " movimentos associados.");
                    owner.onStatementChanged();
                },
                error -> owner.showNotice(FeedbackType.ERROR, "Erro ao auto-conciliar", error.getMessage()));
    }

    static void emitPdfReport(BankReconciliationPanel owner) {
        BankStatementDTO st = (BankStatementDTO) owner.statementCombo.getSelectedItem();
        if (st == null) {
            owner.showNotice(FeedbackType.WARNING, "Selecção necessária", "Seleccione um extracto para emitir relatório.");
            return;
        }

        UIHelper.loadAsync(owner,
                () -> owner.apiClient.downloadReportPdf(st.id()),
                pdfBytes -> {
                    if (pdfBytes != null && pdfBytes.length > 0) {
                        PrintPreviewDialog.show(owner, pdfBytes, "conciliacao-bancaria-" + st.statementReference(), "Relatório de Reconciliação Bancária");
                    } else {
                        ToastManager.show(owner, FeedbackType.WARNING, "O servidor não gerou o ficheiro PDF.");
                    }
                },
                error -> owner.showNotice(FeedbackType.ERROR, "Erro ao gerar relatório", error.getMessage()));
    }

    static void closeStatement(BankReconciliationPanel owner) {
        BankStatementDTO st = (BankStatementDTO) owner.statementCombo.getSelectedItem();
        if (st == null) return;

        long pending = owner.currentItems.stream().filter(item -> item.status() == BankStatementItemStatus.UNMATCHED).count();
        String justification = null;
        if (pending > 0) {
            // Decision 2026-12-01: closing with unreconciled lines needs the manager's justification.
            justification = askJustification(owner, st, pending);
            if (justification == null) return;
        } else {
            boolean confirmed = ModernMessageDialog.confirm(
                    SwingUtilities.getWindowAncestor(owner),
                    FeedbackType.WARNING,
                    "Fechar Reconciliação",
                    "Tem a certeza que deseja fechar este extracto (" + st.statementReference() + ")?\n"
                            + "Uma vez fechado, as vinculações não poderão ser alteradas.",
                    "Fechar Extracto");
            if (!confirmed) return;
        }

        String reason = justification;
        UIHelper.loadAsync(owner,
                () -> owner.apiClient.closeStatement(st.id(), reason),
                closed -> {
                    ToastManager.success(owner, "Extracto " + st.statementReference() + " fechado e reconciliado.");
                    owner.onAccountChanged();
                },
                error -> owner.showNotice(FeedbackType.ERROR, "Não foi possível fechar extracto", error.getMessage()));
    }

    /** The manager's reason for closing with lines still pending, or {@code null} when cancelled or left blank. */
    private static String askJustification(BankReconciliationPanel owner, BankStatementDTO st, long pending) {
        JTextArea reasonArea = new JTextArea(4, 40);
        reasonArea.setLineWrap(true);
        reasonArea.setWrapStyleWord(true);
        JPanel form = UIHelper.createDialogForm("Justificação:", new JScrollPane(reasonArea));
        boolean accepted = new mz.multicore.erp.gui.components.ModernFormDialog(SwingUtilities.getWindowAncestor(owner),
                "Fechar com linhas por conciliar", "fas-lock", "O extracto " + st.statementReference() + " tem "
                        + mz.multicore.erp.architecture.format.DisplayCounts.of(pending, "linha", "linhas") + " por conciliar. Explique porque fecha assim; fica gravado e auditado.", form)
                .setConfirmButton("Fechar Extracto", "fas-lock").showDialog();
        if (!accepted) return null;
        String reason = reasonArea.getText().trim();
        if (reason.isEmpty()) {
            owner.showNotice(FeedbackType.WARNING, "Justificação obrigatória", "Indique porque fecha o extracto com linhas por conciliar.");
            return null;
        }
        return reason;
    }

    static void unmatchSelectedItem(BankReconciliationPanel owner) {
        int row = owner.itemsTable.getSelectedRow();
        if (row < 0) {
            ToastManager.show(owner, FeedbackType.WARNING, "Seleccione um movimento bancário reconciliado para anular a conciliação.");
            return;
        }
        int modelRow = owner.itemsTable.convertRowIndexToModel(row);
        BankStatementItemDTO item = owner.currentItems.get(modelRow);

        UIHelper.loadAsync(owner,
                () -> owner.apiClient.unmatch(item.id()),
                unmatched -> {
                    ToastManager.success(owner, "Conciliação do movimento «" + item.description() + "» desfeita.");
                    owner.onStatementChanged();
                },
                error -> owner.showNotice(FeedbackType.ERROR, "Erro ao desfazer conciliação", error.getMessage()));
    }

    static void updateRowActionButtons(BankReconciliationPanel owner) {
        int row = owner.itemsTable.getSelectedRow();
        if (row < 0 || row >= owner.currentItems.size()) {
            owner.setRowButtonsEnabled(false, false, false);
            return;
        }

        int modelRow = owner.itemsTable.convertRowIndexToModel(row);
        BankStatementItemDTO item = owner.currentItems.get(modelRow);
        BankStatementDTO st = (BankStatementDTO) owner.statementCombo.getSelectedItem();
        boolean isClosed = st != null && st.status() == BankReconciliationStatus.CLOSED;

        if (isClosed) {
            owner.setRowButtonsEnabled(false, false, false);
            return;
        }

        if (item.status() == BankStatementItemStatus.UNMATCHED) {
            owner.setRowButtonsEnabled(true, item.amount().compareTo(BigDecimal.ZERO) < 0, false);
        } else if (item.status() == BankStatementItemStatus.MATCHED) {
            owner.setRowButtonsEnabled(false, false, true);
        } else {
            owner.setRowButtonsEnabled(false, false, false);
        }

        if (owner.operationsMenu != null) {
            owner.operationsMenu.setActionEnabled(0, !isClosed);
            owner.operationsMenu.setActionEnabled(1, owner.manualMatchBtn.isEnabled());
            owner.operationsMenu.setActionEnabled(2, owner.expenseBtn.isEnabled());
            owner.operationsMenu.setActionEnabled(3, owner.unmatchBtn.isEnabled());
        }
    }
}
