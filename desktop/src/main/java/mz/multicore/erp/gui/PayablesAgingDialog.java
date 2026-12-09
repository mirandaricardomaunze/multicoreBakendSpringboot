package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.format.DisplayNumbers;
import mz.multicore.erp.desktop.client.PurchaseApiClient;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.AgingBucketTotalDTO;
import mz.multicore.erp.modules.purchases.dto.PayablesAgingDTO;
import mz.multicore.erp.modules.purchases.dto.SupplierAgingDTO;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;

/**
 * Payables ageing (decision 2026-12-04): what the company owes each supplier, by how late it is against the due
 * date, in base currency. Same buckets as the receivables ageing.
 */
final class PayablesAgingDialog {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private PayablesAgingDialog() {
    }

    static void show(Component owner, PurchaseApiClient api) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(owner), "Antiguidade das Contas a Pagar",
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(980, 520);
        dialog.setLocationRelativeTo(owner);
        JPanel root = DialogChrome.frame("fas-hourglass-half", "Antiguidade das Contas a Pagar",
                "Dívida a fornecedores por escalão de atraso, pelo vencimento (moeda base).", null, null);
        JLabel buckets = new JLabel(" ");
        buckets.setForeground(UIHelper.TEXT_MUTED);
        DefaultTableModel model = new DefaultTableModel(new String[]{"Fornecedor", "NUIT", "Por vencer", "1–30 dias",
                "31–60 dias", "61–90 dias", "Mais de 90", "Total", "Vencido", "Vencimento mais antigo", "Maior atraso (dias)"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        JPanel body = new JPanel(new BorderLayout(0, Spacing.SM));
        body.setOpaque(false);
        body.add(buckets, BorderLayout.NORTH);
        body.add(scroll, BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);
        ModernButton close = ButtonStyles.secondary(UIHelper.createSecondaryButton("Fechar"));
        close.addActionListener(e -> dialog.dispose());
        root.add(DialogChrome.footerWithNote(null, close), BorderLayout.SOUTH);
        dialog.setContentPane(root);
        UIHelper.loadAsync(root, api::getPayablesAging, aging -> fill(aging, buckets, model),
                error -> UserErrors.toast(root, "carregar a antiguidade das contas a pagar", error));
        dialog.setVisible(true);
    }

    private static void fill(PayablesAgingDTO aging, JLabel buckets, DefaultTableModel model) {
        StringBuilder text = new StringBuilder("<html>");
        for (AgingBucketTotalDTO bucket : aging.buckets()) {
            text.append("<b>").append(bucket.label()).append(":</b> ").append(DisplayNumbers.money(bucket.amount()))
                    .append(" MT (").append(bucket.invoiceCount()).append(") &nbsp;·&nbsp; ");
        }
        text.append("<b>Total:</b> ").append(DisplayNumbers.money(aging.total())).append(" MT &nbsp;·&nbsp; <b>Vencido:</b> ")
                .append(DisplayNumbers.money(aging.overdueTotal())).append(" MT</html>");
        buckets.setText(text.toString());
        model.setRowCount(0);
        for (SupplierAgingDTO s : aging.suppliers()) {
            model.addRow(new Object[]{s.supplierName(), s.supplierTaxId() == null ? "—" : s.supplierTaxId(),
                    DisplayNumbers.money(s.corrente()), DisplayNumbers.money(s.ate30()), DisplayNumbers.money(s.de31a60()),
                    DisplayNumbers.money(s.de61a90()), DisplayNumbers.money(s.maisDe90()), DisplayNumbers.money(s.total()),
                    DisplayNumbers.money(s.overdue()), s.oldestDueDate() == null ? "—" : s.oldestDueDate().format(DAY),
                    s.maxDaysOverdue()});
        }
    }
}
