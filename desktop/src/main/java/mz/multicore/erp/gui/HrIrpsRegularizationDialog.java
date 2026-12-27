package mz.multicore.erp.gui;

import mz.multicore.erp.desktop.session.SignedInUser;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ModernFormDialog;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.hr.dto.IrpsRegularizationRowDTO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Excess IRPS withheld with the old configuration: report per employee and month, and approval of the refunds that
 * go on each employee's next payslip (web: IrpsRegularizationPanel).
 */
final class HrIrpsRegularizationDialog {

    private static final Map<String, String> STATUS = Map.of(
            "TO_APPROVE", "Por aprovar", "APPROVED", "Aprovada — no próximo recibo", "APPLIED", "Devolvida");
    private static final String[] COLUMNS = {"", "Colaborador", "Período", "Recibo", "Dependentes", "Retido",
            "Devido (art. 65-A)", "Diferença", "Estado"};

    private HrIrpsRegularizationDialog() {}

    static void open(HRPanel owner) {
        UIHelper.runWithProgress(owner, "A comparar os recibos com a tabela do art. 65-A…",
                owner.hrApiClient::getIrpsRegularization, rows -> show(owner, rows), owner::showActionError);
    }

    private static void show(HRPanel owner, List<IrpsRegularizationRowDTO> rows) {
        if (rows.isEmpty()) {
            owner.showNotice(FeedbackType.INFO, "Sem IRPS a regularizar",
                    "Nenhum recibo de 2026 foi calculado com a configuração antiga com retenção acima da tabela do art. 65-A.");
            return;
        }
        DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
            @Override public Class<?> getColumnClass(int c) { return c == 0 ? Boolean.class : String.class; }
            @Override public boolean isCellEditable(int r, int c) { return c == 0 && awaitsDecision(rows.get(r)) && ownReason(rows.get(r)) == null; }
        };
        for (IrpsRegularizationRowDTO r : rows) {
            String status = STATUS.getOrDefault(r.status(), r.status())
                    + (r.refundPayslipNumber() == null ? "" : " (" + r.refundPayslipNumber() + ")")
                    + (awaitsDecision(r) && ownReason(r) != null ? " (criado por si)" : "");
            model.addRow(new Object[]{Boolean.FALSE, r.employeeName(), String.format("%02d/%d", r.month(), r.year()),
                    r.payslipNumber(), String.valueOf(r.dependents()), UIHelper.formatMzn(r.withheld()),
                    UIHelper.formatMzn(r.due()), UIHelper.formatMzn(r.difference()), status});
        }
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(0).setMaxWidth(36);

        JLabel note = new JLabel("<html>Recibos de 2026 calculados com a configuração antiga (escalões anuais a dividir por 12). "
                + "Os dependentes são os actuais do colaborador: confirme-os com o contabilista. Os recibos emitidos não mudam; "
                + "o valor aprovado entra como devolução no próximo recibo. A recuperação do excesso junto da AT é decisão do contabilista.</html>");
        note.setForeground(UIHelper.TEXT_LIGHT);
        JPanel content = new JPanel(new BorderLayout(0, 8));
        content.setOpaque(false);
        content.add(note, BorderLayout.NORTH);
        content.add(UIHelper.styledScroll(table), BorderLayout.CENTER);

        ModernFormDialog dialog = new ModernFormDialog(UIHelper.mainWindow, "Regularização do IRPS",
                "fas-undo-alt", "IRPS retido a mais, por colaborador e mês", content)
                .setConfirmButton("Aprovar seleccionados", "fas-check")
                .setConfirmBlocked(reasonWhenAllAreOwn(rows))
                .setSize(980, 520);
        dialog.setOnSaveAsync(() -> {
            if (table.isEditing()) table.getCellEditor().stopCellEditing();
            List<Long> ids = new ArrayList<>();
            for (int i = 0; i < rows.size(); i++) {
                if (Boolean.TRUE.equals(model.getValueAt(i, 0))) ids.add(rows.get(i).payslipId());
            }
            if (ids.isEmpty()) throw new IllegalArgumentException("Seleccione pelo menos um recibo por aprovar.");
            return () -> {
                owner.hrApiClient.approveIrpsRefunds(ids);
                return null;
            };
        });
        if (dialog.showDialog()) {
            owner.showNotice(FeedbackType.SUCCESS, "Devolução aprovada",
                    "O IRPS a devolver entra no próximo recibo de cada colaborador.");
        }
    }

    private static boolean awaitsDecision(IrpsRegularizationRowDTO row) {
        return "TO_APPROVE".equals(row.status());
    }

    /** The refund counts as created by whoever created its origin payslip (docs/PERMISSOES_PROFISSIONAIS_SPEC.md §3.3). */
    private static String ownReason(IrpsRegularizationRowDTO row) {
        return SignedInUser.selfApprovalReason(row.createdBy());
    }

    /** The reason to block the whole approval: every refund still to approve comes from the user's own payslips. */
    static String reasonWhenAllAreOwn(List<IrpsRegularizationRowDTO> rows) {
        List<IrpsRegularizationRowDTO> open = rows.stream().filter(HrIrpsRegularizationDialog::awaitsDecision).toList();
        boolean othersToo = open.stream().anyMatch(row -> ownReason(row) == null);
        return open.isEmpty() || othersToo ? null : ownReason(open.get(0));
    }
}
