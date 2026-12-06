package mz.multicore.erp.gui.components;

import mz.multicore.erp.modules.comercial.dto.ClientDTO;
import mz.multicore.erp.modules.comercial.dto.OrderDTO;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

import mz.multicore.erp.modules.audit.dto.AuditLogDTO;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Details of any table row, opened by "Ver detalhes" or a double click: the record's data as a plain form, its real
 * history and PDF export. Written for the person at the counter, not for a developer (docs/DETALHES_REGISTO_SPEC.md).
 */
public final class RecordDetailsDialog {

    public record PropertyItem(String label, String value) {}

    private static final AtomicBoolean OPENING = new AtomicBoolean(false);

    private RecordDetailsDialog() {}

    public static ProductDTO findProduct(JTable table, int row) {
        if (table == null || row < 0 || row >= table.getRowCount()) return null;
        for (int col = 0; col < table.getColumnCount(); col++) {
            if (table.getValueAt(row, col) instanceof ProductDTO p) return p;
        }
        return null;
    }

    public static ClientDTO findClient(JTable table, int row) {
        if (table == null || row < 0 || row >= table.getRowCount()) return null;
        for (int col = 0; col < table.getColumnCount(); col++) {
            if (table.getValueAt(row, col) instanceof ClientDTO c) return c;
        }
        return null;
    }

    public static OrderDTO findOrder(JTable table, int row) {
        if (table == null || row < 0 || row >= table.getRowCount()) return null;
        for (int col = 0; col < table.getColumnCount(); col++) {
            if (table.getValueAt(row, col) instanceof OrderDTO o) return o;
        }
        return null;
    }

    public static void show(JTable table) {
        if (table == null) return;
        if (table.getSelectedRow() < 0) {
            ToastManager.show(table, FeedbackType.INFO, "Seleccione uma linha na tabela para ver os detalhes.");
            return;
        }
        if (!OPENING.compareAndSet(false, true)) return;
        try {
            showInternal(table);
        } finally {
            SwingUtilities.invokeLater(() -> OPENING.set(false));
        }
    }

    private static void showInternal(JTable table) {
        int selectedRow = table.getSelectedRow();
        ProductDTO product = findProduct(table, selectedRow);
        ClientDTO client = findClient(table, selectedRow);
        OrderDTO order = findOrder(table, selectedRow);

        // Plain words only: no row numbers, internal ids or "Registo" placeholders (docs/DETALHES_REGISTO_SPEC.md DR-01).
        String mainTitle = "Detalhes";
        String mainSubtitle = "";
        if (order != null) {
            mainTitle = "Encomenda " + order.orderNumber();
            mainSubtitle = order.clientName() + (order.createdAt() != null ? " · " + order.createdAt().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) : "");
        } else if (product != null) {
            mainTitle = product.name() != null && !product.name().isBlank() ? product.name() : "Artigo";
            mainSubtitle = joined(product.sku() != null && !product.sku().isBlank() ? "SKU " + product.sku() : "",
                    product.barcode() != null && !product.barcode().isBlank() ? "Código de barras " + product.barcode() : "");
        } else if (client != null) {
            mainTitle = client.name() != null && !client.name().isBlank() ? client.name() : "Cliente";
            mainSubtitle = client.taxId() != null && !client.taxId().isBlank() ? "NUIT " + client.taxId() : "";
        } else {
            mainTitle = RecordDetailsText.firstValue(table, selectedRow, mainTitle);
            mainSubtitle = RecordDetailsText.contextLine(table, selectedRow);
        }

        RecordDetailsPropertyExtractor.HeaderTheme theme = RecordDetailsPropertyExtractor.resolveHeaderTheme(table);
        if (order != null) theme = new RecordDetailsPropertyExtractor.HeaderTheme("fas-shopping-bag", UIHelper.ACCENT_BLUE);
        else if (product != null) theme = new RecordDetailsPropertyExtractor.HeaderTheme("fas-box-open", UIHelper.APPROVED_GREEN);
        else if (client != null) theme = new RecordDetailsPropertyExtractor.HeaderTheme("fas-user-tie", UIHelper.ACCENT_BLUE);

        ExecutiveDetailDialog dialog = ExecutiveDetailDialog.create(table, mainTitle);
        dialog.setTitle(mainTitle).setSubtitle(mainSubtitle).setHeaderIcon(theme.icon(), 28, theme.accent());
        RecordDetailsPropertyExtractor.configureDialogKpis(dialog, table, selectedRow, order, product);

        List<PropertyItem> properties = RecordDetailsPropertyExtractor.extractProperties(table, selectedRow, product, client, order);
        dialog.addTab("Dados", "fas-id-card", UIHelper.ACCENT_BLUE, buildPropertySheet(properties));
        if (order != null && order.lines() != null && !order.lines().isEmpty()) {
            dialog.addTab("Artigos", "fas-list", UIHelper.APPROVED_GREEN, RecordDetailsTabBuilder.buildDocumentLinesTable(order));
        }
        String reference = RecordHistoryTab.searchable(order != null ? order.orderNumber() : mainTitle, product != null || client != null);
        AtomicReference<List<AuditLogDTO>> history = new AtomicReference<>(List.of());
        dialog.addTab("Histórico", "fas-history", UIHelper.ACCENT, RecordHistoryTab.build(reference, history));

        RecordDetailsExporter.setupFooterActions(dialog, mainTitle, mainSubtitle, properties, history);
        dialog.showDialog();
    }

    private static String joined(String a, String b) {
        if (a.isBlank()) return b;
        return b.isBlank() ? a : a + " · " + b;
    }

    /** The record's fields as a simple form, in the table's column order and with the table's formatting. */
    public static JComponent buildPropertySheet(List<PropertyItem> items) {
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        form.setBorder(new EmptyBorder(Spacing.MD, Spacing.LG, Spacing.MD, Spacing.LG));
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.NORTHWEST;
        g.insets = new Insets(Spacing.XS, 0, Spacing.XS, Spacing.LG);
        int row = 0;
        for (PropertyItem item : items) {
            JLabel label = new JLabel(item.label());
            label.setFont(Typography.BODY);
            label.setForeground(UIHelper.TEXT_MUTED);
            JLabel value = new JLabel(item.value() == null || item.value().isBlank() ? "—" : item.value());
            value.setFont(Typography.EMPHASIS);
            value.setForeground(UIHelper.TEXT_LIGHT);
            g.gridy = row++;
            g.gridx = 0;
            g.weightx = 0;
            form.add(label, g);
            g.gridx = 1;
            g.weightx = 1;
            form.add(value, g);
        }
        g.gridy = row;
        g.weighty = 1;
        form.add(Box.createVerticalGlue(), g);
        JScrollPane scroll = new JScrollPane(form);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        return scroll;
    }

    public static boolean isHidden(JTable table, int viewColumn) {
        var column = table.getColumnModel().getColumn(viewColumn);
        return column.getWidth() == 0 && column.getMaxWidth() == 0;
    }

    public static String valueText(Object value) {
        if (value == null) return "";
        if (value instanceof ProductDTO p) return p.name() != null && !p.name().isBlank() ? p.name() : (p.reference() != null ? p.reference() : "Artigo");
        if (value instanceof ClientDTO c) return c.name() != null && !c.name().isBlank() ? c.name() : "Cliente";
        if (value instanceof OrderDTO o) return o.orderNumber() != null ? o.orderNumber() : "Encomenda";
        if (value instanceof mz.multicore.erp.modules.purchases.dto.SupplierDTO s) return s.name() != null && !s.name().isBlank() ? s.name() : "Fornecedor";
        if (value instanceof mz.multicore.erp.modules.inventory.dto.WarehouseDTO w) return w.name() != null && !w.name().isBlank() ? w.name() : "Armazém";
        String s = String.valueOf(value);
        if (s.startsWith("ProductDTO[") && s.contains("name=")) {
            int idx = s.indexOf("name="), end = s.indexOf(",", idx);
            if (end == -1) end = s.indexOf("]", idx);
            if (end > idx + 5) return s.substring(idx + 5, end).trim();
        }
        if (s.startsWith("ClientDTO[") && s.contains("name=")) {
            int idx = s.indexOf("name=");
            int end = s.indexOf(",", idx);
            if (end == -1) end = s.indexOf("]", idx);
            if (end > idx + 5) return s.substring(idx + 5, end).trim();
        }
        return s;
    }
}
