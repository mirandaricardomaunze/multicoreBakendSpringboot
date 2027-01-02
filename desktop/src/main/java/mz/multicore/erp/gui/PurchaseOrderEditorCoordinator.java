package mz.multicore.erp.gui;

import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderLineRequest;
import mz.multicore.erp.modules.purchases.dto.PurchaseOrderDTO;
import mz.multicore.erp.modules.purchases.dto.PurchaseOrderLineDTO;

import javax.swing.*;
import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/** Coordinator of the grid and direct editing of order lines. */
final class PurchaseOrderEditorCoordinator {

    private final ComprasPanel owner;
    private final PurchaseOrdersPanel panel;
    private boolean stoppingCellEdit;

    PurchaseOrderEditorCoordinator(ComprasPanel owner, PurchaseOrdersPanel panel) {
        this.owner = owner;
        this.panel = panel;
    }

    void configureProductCellEditor(JTable poLinesTable) {
        if (poLinesTable == null || poLinesTable.getColumnCount() == 0) return;
        ProductSearchComboBox poCellSearchCombo = new ProductSearchComboBox(owner.productsList);
        poCellSearchCombo.setOnLookupRequested(() -> {
            panel.stopPoCellEditing();
            openPoProductLookup(poLinesTable);
        });
        poLinesTable.getColumnModel().getColumn(0).setCellEditor(ProductSearchComboBox.createTableCellEditor(poCellSearchCombo));
    }

    void openPoProductLookup(JTable poLinesTable) {
        if (!panel.isLineGridEditable()) return;
        panel.stopPoCellEditing();
        Window win = SwingUtilities.getWindowAncestor(poLinesTable != null ? poLinesTable : owner);
        Frame frame = win instanceof Frame f ? f : null;
        ProductLookupDialog.show(frame, owner.productsList, selected -> applySelectedPoProducts(poLinesTable, selected));
    }

    private void applySelectedPoProducts(JTable poLinesTable, List<ProductDTO> selected) {
        if (selected == null || selected.isEmpty() || !panel.isLineGridEditable()) return;
        panel.stopPoCellEditing();
        int viewRow = poLinesTable != null ? poLinesTable.getSelectedRow() : -1;
        int modelRow = (viewRow >= 0 && poLinesTable != null) ? poLinesTable.convertRowIndexToModel(viewRow) : -1;
        boolean fillCurrent = (modelRow >= 0 && modelRow < owner.poDraftLines.size()
                && (owner.poDraftLines.get(modelRow).productId() == null || owner.poDraftLines.get(modelRow).productId() <= 0L));

        int targetModelRow = modelRow;
        for (int i = 0; i < selected.size(); i++) {
            ProductDTO p = selected.get(i);
            if (p == null) continue;
            // The average cost has 4 decimals; a document price has 2.
            BigDecimal price = (p.purchasePrice() != null ? p.purchasePrice() : (p.unitPrice() != null ? p.unitPrice() : BigDecimal.ZERO))
                    .setScale(2, java.math.RoundingMode.HALF_UP);
            if (i == 0 && fillCurrent) {
                owner.poDraftLines.set(modelRow, new CreatePurchaseOrderLineRequest(
                        p.id(), BigDecimal.ONE, price, null, null, null));
                targetModelRow = modelRow;
            } else {
                owner.poDraftLines.add(new CreatePurchaseOrderLineRequest(
                        p.id(), BigDecimal.ONE, price, null, null, null));
                targetModelRow = owner.poDraftLines.size() - 1;
            }
        }
        panel.refreshPoRows();
        panel.setEditorDirty(true);
        editLineWhenShown(poLinesTable, targetModelRow, 1);
    }

    /** Puts the cursor in a line. The pager shows new rows only in the next turn of the event queue, so it waits for it. */
    private static void editLineWhenShown(JTable poLinesTable, int modelRow, int column) {
        if (poLinesTable == null || modelRow < 0) return;
        SwingUtilities.invokeLater(() -> {
            ClientTablePagination.reveal(poLinesTable, modelRow);
            int row = modelRow < poLinesTable.getModel().getRowCount() ? poLinesTable.convertRowIndexToView(modelRow) : -1;
            if (row < 0) return;
            poLinesTable.setRowSelectionInterval(row, row);
            poLinesTable.scrollRectToVisible(poLinesTable.getCellRect(row, column, true));
            if (poLinesTable.editCellAt(row, column) && poLinesTable.getEditorComponent() != null) {
                poLinesTable.getEditorComponent().requestFocusInWindow();
            }
        });
    }

    void addBlankPoLine(JTable poLinesTable) {
        if (!panel.isLineGridEditable()) return;
        panel.stopPoCellEditing();
        ProductDTO product = owner.productsList.isEmpty() ? null : owner.productsList.get(0);
        owner.poDraftLines.add(new CreatePurchaseOrderLineRequest(
                product == null ? 0L : product.id(), BigDecimal.ONE, BigDecimal.ZERO,
                null, null, null));
        panel.refreshPoRows();
        panel.setEditorDirty(true);
        editLineWhenShown(poLinesTable, owner.poDraftLines.size() - 1, 0);
    }

    void removeSelectedPoLine(JTable poLinesTable) {
        if (!panel.isLineGridEditable()) return;
        panel.stopPoCellEditing();
        int viewRow = poLinesTable.getSelectedRow();
        if (viewRow < 0) return;
        int row = poLinesTable.convertRowIndexToModel(viewRow);
        if (row >= 0 && row < owner.poDraftLines.size()) {
            owner.poDraftLines.remove(row);
            panel.refreshPoRows();
            panel.setEditorDirty(true);
        }
    }

    /** Ctrl+U on the order lines: quantity given in a purchase unit (pallet, bag), converted to the base unit. */
    void installUnitEntry(JTable poLinesTable, mz.multicore.erp.desktop.client.UnitsApiClient unitsApiClient) {
        mz.multicore.erp.gui.sector.SectorDesktopWiring.installPurchaseUnitEntry(poLinesTable, unitsApiClient,
                () -> selectedProductId(poLinesTable), qty -> setSelectedQuantity(poLinesTable, qty));
    }

    /** Product of the selected line, or {@code null}; used by Ctrl+U "quantidade noutra unidade". */
    Long selectedProductId(JTable poLinesTable) {
        int row = selectedLine(poLinesTable);
        Long productId = row < 0 ? null : owner.poDraftLines.get(row).productId();
        return productId == null || productId <= 0L ? null : productId;
    }

    /** Ctrl+U: the selected line takes the base quantity of "3 paletes"; price, batch and VAT stay as they were. */
    void setSelectedQuantity(JTable poLinesTable, BigDecimal baseQuantity) {
        int row = selectedLine(poLinesTable);
        if (row < 0 || baseQuantity == null || !panel.isLineGridEditable()) return;
        CreatePurchaseOrderLineRequest line = owner.poDraftLines.get(row);
        owner.poDraftLines.set(row, new CreatePurchaseOrderLineRequest(line.productId(), baseQuantity, line.unitPrice(),
                line.batchNumber(), line.expirationDate(), line.serialNumber(), line.taxRate()));
        panel.refreshPoRows();
        panel.setEditorDirty(true);
        int view = poLinesTable.convertRowIndexToView(row);
        if (view >= 0) poLinesTable.setRowSelectionInterval(view, view);
    }

    /**
     * Commits the cell being edited. Committing rebuilds the rows, which asks to stop editing again while the table
     * still reports an editor: without this guard the two called each other until the stack ran out.
     */
    void stopCellEditing(JTable poLinesTable) {
        if (stoppingCellEdit || poLinesTable == null || !poLinesTable.isEditing()) return;
        stoppingCellEdit = true;
        try {
            if (!poLinesTable.getCellEditor().stopCellEditing()) poLinesTable.getCellEditor().cancelCellEditing();
        } finally {
            stoppingCellEdit = false;
        }
    }

    /** Cells of one line. "Recebido" is what the supplier already delivered: the quantity cannot go below it. */
    Object[] rowOf(CreatePurchaseOrderLineRequest line, PurchaseOrderDTO order) {
        return new Object[]{
                productById(line.productId()), line.quantity(), BigDecimal.ZERO, BigDecimal.ZERO, received(order, line.productId()),
                line.unitPrice(), line.batchNumber() == null ? "" : line.batchNumber(),
                line.expirationDate() == null ? "" : line.expirationDate().toString(),
                line.serialNumber() == null ? "" : line.serialNumber(), line.quantity().multiply(line.unitPrice())};
    }

    /** Rewrites one row in place, so the cursor and the selection stay where the user is typing. */
    void showLine(int row, PurchaseOrderDTO order) {
        Object[] cells = rowOf(owner.poDraftLines.get(row), order);
        for (int column = 0; column < cells.length; column++) owner.poLinesModel.setValueAt(cells[column], row, column);
    }

    private static BigDecimal received(PurchaseOrderDTO order, Long productId) {
        if (order == null || order.lines() == null) return BigDecimal.ZERO;
        return order.lines().stream()
                .filter(line -> line.productId() != null && line.productId().equals(productId) && line.receivedQuantity() != null)
                .map(PurchaseOrderLineDTO::receivedQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private int selectedLine(JTable poLinesTable) {
        panel.stopPoCellEditing();
        int view = poLinesTable == null ? -1 : poLinesTable.getSelectedRow();
        int row = view < 0 ? -1 : poLinesTable.convertRowIndexToModel(view);
        return row < owner.poDraftLines.size() ? row : -1;
    }

    ProductDTO productById(Long id) {
        return owner.productsList.stream().filter(product -> product.id().equals(id)).findFirst().orElse(null);
    }

    BigDecimal decimalAt(int row, int column) {
        Object value = owner.poLinesModel.getValueAt(row, column);
        if (value == null || String.valueOf(value).isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(String.valueOf(value).trim().replace(',', '.')); }
        catch (NumberFormatException ignored) { return BigDecimal.ZERO; }
    }

    String textAt(int row, int column) {
        String value = String.valueOf(owner.poLinesModel.getValueAt(row, column)).trim();
        return value.isBlank() || "null".equals(value) ? null : value;
    }

    LocalDate dateAt(int row, int column) {
        String value = textAt(row, column);
        if (value == null) return null;
        try { return LocalDate.parse(value); }
        catch (DateTimeParseException error) { throw new RuntimeException("Validade inválida na linha " + (row + 1) + ". Use aaaa-MM-dd."); }
    }

    ModernPanel buildDraftCard(JScrollPane linesScroll, JPanel poFooter,
                               Runnable addBlankAction, Runnable removeAction, Runnable lookupAction) {
        ModernPanel draftCard = new ModernPanel(16);
        draftCard.setLayout(new BorderLayout(0, 10));
        draftCard.setBorder(BorderFactory.createEmptyBorder(Spacing.MD, Spacing.LG, Spacing.MD, Spacing.LG));
        ModernButton addGridLineBtn = UIHelper.createAddLineButton();
        addGridLineBtn.setText("Adicionar linha");
        addGridLineBtn.addActionListener(event -> addBlankAction.run());
        ModernButton removeGridLineBtn = UIHelper.createDangerButton("Remover item");
        removeGridLineBtn.setIcon(UIHelper.icon("fas-trash", 14));
        removeGridLineBtn.addActionListener(event -> removeAction.run());
        ModernButton lookupBtn = UIHelper.createProductLookupButton(lookupAction::run);
        JLabel gridHint = new JLabel("Edição directa na grelha: Produto, Qtd, Emb., Cx., preço, lote, validade e série.");
        gridHint.setForeground(UIHelper.TEXT_MUTED);
        draftCard.add(UIHelper.tableCardTop("Linhas da Encomenda", gridHint,
                lookupBtn, addGridLineBtn, removeGridLineBtn), BorderLayout.NORTH);
        draftCard.add(linesScroll, BorderLayout.CENTER);
        draftCard.add(poFooter, BorderLayout.SOUTH);
        return draftCard;
    }
}
