package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.quantity.PackagingComposition;
import mz.multicore.erp.gui.components.*;
import mz.multicore.erp.modules.comercial.dto.ProductDTO;

import javax.swing.JTable;
import javax.swing.SwingUtilities;
import java.math.BigDecimal;
import java.util.function.IntFunction;

import static mz.multicore.erp.gui.StockTransferEditorRowCalculator.COL_PRODUCT;
import static mz.multicore.erp.gui.StockTransferEditorRowCalculator.COL_QUANTITY;

/** "Em caixas" of the transfer grid: the selected line's quantity typed in boxes (CADASTRO_POR_CAIXAS_SPEC §6.2). */
final class StockTransferBoxesAction {

    private StockTransferBoxesAction() {}

    static ModernButton button(JTable linesTable, IntFunction<PackagingComposition> compositionOfRow) {
        ModernButton button = UIHelper.createSecondaryButton("Em caixas");
        button.setIcon(UIHelper.icon("fas-boxes", 14, UIHelper.ACCENT_BLUE));
        button.setToolTipText("Escrever a quantidade da linha seleccionada em caixas, embalagens e unidades");
        button.addActionListener(event -> {
            if (linesTable.isEditing()) linesTable.getCellEditor().stopCellEditing();
            int viewRow = linesTable.getSelectedRow();
            if (viewRow < 0) {
                ToastManager.show(SwingUtilities.getWindowAncestor(linesTable), FeedbackType.WARNING, "Seleccione a linha a escrever em caixas.");
                return;
            }
            int row = linesTable.convertRowIndexToModel(viewRow);
            Object product = linesTable.getModel().getValueAt(row, COL_PRODUCT);
            PackagingQuantityDialog.ask(SwingUtilities.getWindowAncestor(linesTable), "Quantidade em caixas",
                    product instanceof ProductDTO p ? p.name() : "Artigo", compositionOfRow.apply(row),
                    StockTransferEditorRowCalculator.decimal(linesTable.getModel().getValueAt(row, COL_QUANTITY)))
                    .ifPresent(units -> linesTable.getModel().setValueAt(BigDecimal.valueOf(units), row, COL_QUANTITY));
        });
        return button;
    }
}
