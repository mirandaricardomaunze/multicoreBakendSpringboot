package mz.multicore.erp.gui.sector;

import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.gui.sector.contingency.PickupContingencySlip;
import mz.multicore.erp.gui.sector.contingency.PickupOfflineDesk;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.function.BiConsumer;

/**
 * The provisional pickup slips of this computer and the state of each (SA-C20 §3.3), opened from the
 * "Sem ligação (N)" indicator, with "Sincronizar agora". Synced slips show their LV number; refused ones the
 * reason, while they wait for the manager.
 */
final class PickupContingencyQueueDialog {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final String[] COLUMNS = {"Chave", "Emitido", "Cliente", "Fatura", "Estado", "Talão LV / motivo"};

    private final PickupOfflineDesk desk;
    private final Long companyId;
    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };

    private PickupContingencyQueueDialog(PickupOfflineDesk desk, Long companyId) {
        this.desk = desk;
        this.companyId = companyId;
    }

    /** Opens the list; {@code sync} receives the dialog content and what to run when the sync pass ends. */
    static void show(PickupOfflineDesk desk, Long companyId, BiConsumer<Component, Runnable> sync, Runnable onChanged) {
        PickupContingencyQueueDialog view = new PickupContingencyQueueDialog(desk, companyId);
        JComponent[] content = new JComponent[1];
        content[0] = view.build(() -> sync.accept(content[0], () -> {
            view.reload();
            onChanged.run();
        }));
        new ModernFormDialog(UIHelper.mainWindow, "Talões Provisórios", "fas-wifi",
                desk.pendingCount(companyId) + " por sincronizar", content[0])
                .asReadOnly("Fechar")
                .showDialog();
    }

    static JComponent content(PickupOfflineDesk desk, Long companyId, Runnable syncNow) {
        return new PickupContingencyQueueDialog(desk, companyId).build(syncNow);
    }

    private JComponent build(Runnable syncNow) {
        JTable table = new JTable(model);
        UIHelper.styleTable(table);
        table.getColumnModel().getColumn(4).setCellRenderer(TableCellRenderers.status());
        JScrollPane scroll = new JScrollPane(table);
        UIHelper.styleScrollPane(scroll);
        TableEmptyState.install(scroll);
        scroll.setPreferredSize(new Dimension(780, 320));

        ModernButton syncBtn = UIHelper.createPrimaryButton("Sincronizar agora");
        syncBtn.setIcon(UIHelper.icon("fas-sync-alt", 14));
        syncBtn.setToolTipText("Envia já ao servidor os talões por sincronizar, pela ordem de emissão");
        syncBtn.addActionListener(e -> syncNow.run());

        ModernPanel card = new ModernPanel(14);
        card.setLayout(new BorderLayout(0, 8));
        card.setBorder(new EmptyBorder(Spacing.SM, Spacing.SM, Spacing.SM, Spacing.SM));
        card.add(ResponsiveSupport.cardTop("Emitidos sem ligação neste computador", null, syncBtn), BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        reload();
        return card;
    }

    private void reload() {
        model.setRowCount(0);
        for (PickupContingencySlip slip : desk.slips(companyId)) {
            model.addRow(new Object[]{slip.key(), slip.issuedAt() == null ? "—" : DATE_TIME.format(slip.issuedAt()),
                    slip.clientName(), slip.invoiceNumber(), slip.status().label(), outcome(slip)});
        }
    }

    private static String outcome(PickupContingencySlip slip) {
        if (slip.slipNumber() != null) return slip.slipNumber();
        if (slip.message() != null) return slip.message();
        return "Aguarda ligação";
    }
}
