package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.gui.components.FeedbackType;
import mz.multicore.erp.gui.components.ToastManager;
import mz.multicore.erp.gui.components.UIHelper;
import mz.multicore.erp.modules.inventory.dto.InventoryItemDTO;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.UpdateInventoryItemCountRequest;

import javax.swing.*;
import javax.swing.event.TableModelEvent;
import javax.swing.table.DefaultTableModel;
import java.math.BigDecimal;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Saves the count typed in the table's "Contado" column (SPEC-ICF §4.3): an invalid value shows a warning,
 * restores the previous value in the cell and is not sent to the server; an accepted value immediately shows the preview
 * ({@link PhysicalInventoryCountPreview}), which the server's response confirms or, on error, undoes; the result
 * appears in {@link PhysicalInventorySaveFeedback} ("Guardado" / "Não guardado", §4.4).
 */
final class PhysicalInventoryCountEditHandler {

    static final int COUNTED_COLUMN = 3;

    private final JComponent parent;
    private final DefaultTableModel tableModel;
    private final JButton triggerBtn;
    private final Supplier<InventorySessionDTO> sessionSupplier;
    private final InventoryPhysicalCountingApiClient apiClient;
    private final Consumer<InventorySessionDTO> onSessionUpdated;
    private final PhysicalInventorySaveFeedback saveFeedback;
    private boolean reverting;

    PhysicalInventoryCountEditHandler(JComponent parent, DefaultTableModel tableModel, JButton triggerBtn,
                                      Supplier<InventorySessionDTO> sessionSupplier,
                                      InventoryPhysicalCountingApiClient apiClient,
                                      Consumer<InventorySessionDTO> onSessionUpdated,
                                      PhysicalInventorySaveFeedback saveFeedback) {
        this.parent = parent;
        this.tableModel = tableModel;
        this.triggerBtn = triggerBtn;
        this.sessionSupplier = sessionSupplier;
        this.apiClient = apiClient;
        this.onSessionUpdated = onSessionUpdated;
        this.saveFeedback = saveFeedback;
    }

    void install() {
        tableModel.addTableModelListener(e -> {
            if (!reverting && e.getType() == TableModelEvent.UPDATE && e.getColumn() == COUNTED_COLUMN) {
                onCountEdited(e.getFirstRow());
            }
        });
    }

    private void onCountEdited(int row) {
        InventorySessionDTO session = sessionSupplier.get();
        if (session == null || session.items() == null || row < 0 || row >= tableModel.getRowCount()) return;
        String code = String.valueOf(tableModel.getValueAt(row, 0));
        InventoryItemDTO item = session.items().stream()
                .filter(i -> code.equals(i.productCode())).findFirst().orElse(null);
        if (item == null) return;
        BigDecimal count;
        try {
            count = PhysicalInventoryCountParser.parse(String.valueOf(tableModel.getValueAt(row, COUNTED_COLUMN)));
        } catch (IllegalArgumentException ex) {
            ToastManager.show(parent, FeedbackType.WARNING, ex.getMessage());
            revert(row, item);
            return;
        }
        // Preview right away (difference, impact, KPIs); outside the current event so the table is not rebuilt inside it.
        InventorySessionDTO preview = PhysicalInventoryCountPreview.withCount(session, item.id(), count);
        SwingUtilities.invokeLater(() -> publish(preview));
        UpdateInventoryItemCountRequest req = new UpdateInventoryItemCountRequest(item.id(), count, null, false, null);
        UIHelper.submitAsync(triggerBtn, () -> apiClient.recordCount(session.id(), req), updated -> {
            publish(updated);
            saveFeedback.saved(item.productName() + " · contado " + PhysicalInventoryFormat.quantity(count));
        }, ex -> {
            publish(session);
            saveFeedback.failed(ex.getMessage());
            ToastManager.show(parent, FeedbackType.ERROR, "Contagem não guardada: " + ex.getMessage());
        });
    }

    private void publish(InventorySessionDTO session) {
        if (onSessionUpdated != null) onSessionUpdated.accept(session);
    }

    private void revert(int row, InventoryItemDTO item) {
        reverting = true;
        try {
            tableModel.setValueAt(PhysicalInventoryFormat.quantity(item.countedQuantity()), row, COUNTED_COLUMN);
        } finally {
            reverting = false;
        }
    }
}
