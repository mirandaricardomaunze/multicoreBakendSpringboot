package mz.multicore.erp.gui;

import mz.multicore.erp.architecture.security.CurrentUserContext;
import mz.multicore.erp.desktop.client.ComercialApiClient;
import mz.multicore.erp.desktop.client.FinanceApiClient;
import mz.multicore.erp.desktop.client.InventoryApiClient;
import mz.multicore.erp.desktop.client.PurchaseApiClient;
import mz.multicore.erp.modules.purchases.dto.CreatePurchaseOrderLineRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import java.awt.Component;
import java.awt.Container;
import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Typing in the supplier order grid: committing the cell rebuilt the rows, which committed the cell again, without
 * end (StackOverflowError on "Editar / Consultar" and "Remover item", found 2027-01-02).
 */
class PurchaseOrderGridEditTest {

    @AfterEach
    void clear() {
        CurrentUserContext.clear();
    }

    @Test
    @DisplayName("Editar a quantidade na grelha da encomenda a fornecedor grava uma vez e não entra em ciclo")
    void committingACellUpdatesTheLineOnce() throws Exception {
        CurrentUserContext.setCurrentUser("ana", "ADMIN");
        CurrentUserContext.setCurrentCompanyId(1L);
        ComprasPanel[] built = new ComprasPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            ComprasPanel panel = new ComprasPanel(mock(PurchaseApiClient.class), mock(InventoryApiClient.class),
                    mock(ComercialApiClient.class), mock(FinanceApiClient.class));
            panel.purchaseOrdersPanel.setLineGridEditable(true);
            panel.poDraftLines.clear();
            panel.poDraftLines.add(new CreatePurchaseOrderLineRequest(7L, BigDecimal.ONE, BigDecimal.TEN, null, null, null));
            panel.purchaseOrdersPanel.refreshPoRows();
            built[0] = panel;
        });
        // The pager shows new rows in the next turn of the event queue.
        SwingUtilities.invokeAndWait(() -> {
            ComprasPanel panel = built[0];
            JTable table = tableOf(panel.poFormContent, panel);

            assertThat(table.editCellAt(0, 1)).isTrue();
            ((JTextComponent) table.getEditorComponent()).setText("12");
            assertThat(table.getCellEditor().stopCellEditing()).isTrue();

            assertThat(panel.poDraftLines).hasSize(1);
            assertThat(panel.poDraftLines.get(0).quantity()).isEqualByComparingTo("12");
            assertThat(panel.poTotalLabel.getText()).contains("120,00");
            assertThat(table.isEditing()).isFalse();
            assertThat(table.getRowCount()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("Adicionar linha deixa o cursor na linha nova")
    void addingALineStartsEditingIt() throws Exception {
        CurrentUserContext.setCurrentUser("ana", "ADMIN");
        CurrentUserContext.setCurrentCompanyId(1L);
        ComprasPanel[] built = new ComprasPanel[1];
        SwingUtilities.invokeAndWait(() -> {
            built[0] = new ComprasPanel(mock(PurchaseApiClient.class), mock(InventoryApiClient.class),
                    mock(ComercialApiClient.class), mock(FinanceApiClient.class));
            built[0].purchaseOrdersPanel.setLineGridEditable(true);
            built[0].poDraftLines.clear();
            built[0].purchaseOrdersPanel.addBlankPoLine();
        });
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> built[0].purchaseOrdersPanel.addBlankPoLine());
        SwingUtilities.invokeAndWait(() -> { });
        SwingUtilities.invokeAndWait(() -> {
            JTable table = tableOf(built[0].poFormContent, built[0]);
            assertThat(table.getRowCount()).isEqualTo(2);
            assertThat(table.getSelectedRow()).isEqualTo(1);
            assertThat(table.isEditing()).isTrue();
            assertThat(table.getEditingRow()).isEqualTo(1);
        });
    }

    private static JTable tableOf(Container root, ComprasPanel panel) {
        for (Component child : root.getComponents()) {
            if (child instanceof JTable table && table.getModel() == panel.poLinesModel) return table;
            if (child instanceof Container nested) {
                JTable found = tableOf(nested, panel);
                if (found != null) return found;
            }
        }
        return null;
    }
}
