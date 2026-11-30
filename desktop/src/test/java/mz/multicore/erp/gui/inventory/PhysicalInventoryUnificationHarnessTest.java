package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.desktop.client.InventoryApiClient;
import mz.multicore.erp.desktop.client.InventoryPhysicalCountingApiClient;
import mz.multicore.erp.gui.components.ActionMenuButton;
import mz.multicore.erp.modules.inventory.dto.InventorySessionDTO;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import javax.swing.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** ICF-UI-01 (SPEC-ICF §4.1): um só "Inventário Físico" no Stock; a folha de contagem vive no separador. */
class PhysicalInventoryUnificationHarnessTest {

    private static final Path GUI = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui");

    @Test
    @DisplayName("ICF-UI-01: o diálogo antigo de contagens saiu do desktop")
    void icfUi01_oldCountDialogIsGone() throws IOException {
        assertThat(GUI.resolve("StockInventoryCountActions.java")).doesNotExist();
        String stock = Files.readString(GUI.resolve("StockPanel.java"));
        assertThat(stock)
                .doesNotContain("StockInventoryCountActions")
                .doesNotContain("openPhysicalInventoryDialog")
                .doesNotContain("addAction(\"Inventário Físico\"")
                .doesNotContain("inventoryCountApiClient.");
    }

    @Test
    @DisplayName("ICF-UI-01: o Stock só tem o separador \"Inventário Físico\", que recebe o cliente da folha")
    void icfUi01_stockKeepsOnlyTheTab() throws IOException {
        String stock = Files.readString(GUI.resolve("StockPanel.java"));
        assertThat(occurrences(stock, "\"Inventário Físico\"")).isEqualTo(1);
        assertThat(stock).contains("stockTabs.addTab(\"Inventário Físico\"")
                .contains("PhysicalInventoryPanel(physicalCountingApiClient, inventoryApiClient)");
    }

    @Test
    @DisplayName("ICF-UI-01: o separador imprime o dossiê e a folha de contagem pelo menu Imprimir")
    void icfUi01_tabOffersCountSheet() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PhysicalInventoryPanel panel = new PhysicalInventoryPanel(new EmptyCountingClient(),
                    Mockito.mock(InventoryApiClient.class));
            ActionMenuButton print = panel.getPrintMenu();
            assertThat(print.getText()).isEqualTo("Imprimir");
            List<String> actions = new ArrayList<>();
            for (int i = 0; i < print.actionCount(); i++) actions.add(print.actionAt(i).getText());
            assertThat(actions).containsExactly("Dossiê PDF", "Folha de Contagem");
        });
    }

    @Test
    @DisplayName("ICF-UI-01: a folha deixa escolher todos os armazéns ou um armazém")
    void icfUi01_countSheetWarehouseChoice() {
        List<WarehouseDTO> warehouses = List.of(warehouse(7L, "Loja Central"), warehouse(9L, "Armazém Matola"));

        assertThat(PhysicalInventoryCountSheetAction.warehouseOptions(warehouses))
                .containsExactly("Todos os armazéns", "Loja Central", "Armazém Matola");
        assertThat(PhysicalInventoryCountSheetAction.warehouseIdAt(warehouses, 0)).isNull();
        assertThat(PhysicalInventoryCountSheetAction.warehouseIdAt(warehouses, 1)).isEqualTo(7L);
        assertThat(PhysicalInventoryCountSheetAction.warehouseIdAt(warehouses, 2)).isEqualTo(9L);
        assertThat(PhysicalInventoryCountSheetAction.warehouseIdAt(warehouses, -1)).isNull();
        assertThat(PhysicalInventoryCountSheetAction.warehouseOptions(List.of())).containsExactly("Todos os armazéns");
        assertThat(PhysicalInventoryCountSheetAction.fileName("Loja Central")).isEqualTo("folha-contagem-Loja Central");
    }

    @Test
    @DisplayName("ICF-UI-01: a folha usa o serviço existente (sem quantidades do sistema) e abre o modal de impressão")
    void icfUi01_countSheetReusesExistingPrint() throws IOException {
        String action = Files.readString(GUI.resolve(Path.of("inventory", "PhysicalInventoryCountSheetAction.java")));
        assertThat(action).contains("inventoryApiClient.renderCountSheet(", "PrintPreviewDialog.show(",
                "getWarehousesByCompany(");
    }

    private static int occurrences(String source, String needle) {
        int count = 0;
        for (int at = source.indexOf(needle); at >= 0; at = source.indexOf(needle, at + 1)) count++;
        return count;
    }

    private static WarehouseDTO warehouse(Long id, String name) {
        return new WarehouseDTO(id, name, null, null, null, 1L, null, true, null, null, true);
    }

    private static final class EmptyCountingClient extends InventoryPhysicalCountingApiClient {
        EmptyCountingClient() { super(null); }
        @Override public List<InventorySessionDTO> listSessions() { return List.of(); }
    }
}
