package mz.multicore.erp.gui.inventory;

import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewDTO;
import mz.multicore.erp.modules.inventory.dto.InventoryClosePreviewLineDTO;
import mz.multicore.erp.modules.inventory.dto.WarehouseDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** ICF-UI-02 and ICF-UI-03 (SPEC-ICF §5.2, §5.4, §5.5): warehouse on opening, counters only count, summary before closing. */
class PhysicalInventoryCloseUiHarnessTest {

    private static final Path INVENTORY = Path.of("src", "main", "java", "mz", "multicore", "erp", "gui", "inventory");

    @Test
    @DisplayName("ICF-UI-02: a nova sessão só oferece armazéns activos")
    void icfUi02_newSessionOffersOnlyActiveWarehouses() {
        List<WarehouseDTO> warehouses = List.of(warehouse(1L, "Loja Central", true), warehouse(2L, "Antigo", false),
                warehouse(3L, "Armazém Matola", true));

        assertThat(PhysicalInventoryOperationsCoordinator.activeWarehouses(warehouses))
                .extracting(WarehouseDTO::name).containsExactly("Loja Central", "Armazém Matola");
        assertThat(PhysicalInventoryOperationsCoordinator.activeWarehouses(null)).isEmpty();
    }

    @Test
    @DisplayName("ICF-UI-02: a nova sessão pede o armazém e envia-o ao servidor")
    void icfUi02_newSessionAsksForTheWarehouse() throws IOException {
        String coordinator = read("PhysicalInventoryOperationsCoordinator.java");
        assertThat(coordinator)
                .contains("\"Armazém a inventariar:\"")
                .contains("UIHelper.createComboBox(warehouses.toArray(WarehouseDTO[]::new), WarehouseDTO::name)")
                .contains("warehouse == null ? null : warehouse.id()")
                .doesNotContain("new CreateInventorySessionRequest(desc, false, null)");
    }

    @Test
    @DisplayName("ICF-UI-02: quem conta não vê abrir, ciclo da sessão nem imprimir")
    void icfUi02_countersDoNotSeeManagementControls() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            JButton open = new JButton("Nova Sessão");
            JButton cycle = new JButton("Ciclo da Sessão");
            PhysicalInventoryViewCoordinator.showManagementOnlyTo(false, open, cycle, null);
            assertThat(open.isVisible()).isFalse();
            assertThat(cycle.isVisible()).isFalse();
            PhysicalInventoryViewCoordinator.showManagementOnlyTo(true, open, cycle);
            assertThat(open.isVisible()).isTrue();
            assertThat(cycle.isVisible()).isTrue();
        });
        assertThat(read("PhysicalInventoryPanel.java")).contains(
                "showManagementOnlyTo(SignedInUser.isManagerOrAdmin(), newSessionBtn, sessionActionsMenu, printPdfBtn)");
    }

    @Test
    @DisplayName("ICF-UI-02: o cabeçalho mostra o armazém e só se conta com a sessão em contagem")
    void icfUi02_headerShowsWarehouseAndCountingNeedsInProgress() throws IOException {
        String view = read("PhysicalInventoryViewCoordinator.java");
        assertThat(view).contains("session.warehouseName()")
                .contains("enableControls(inProgress, barcodeField, manualQty, recordBtn)")
                .contains("sessionMenu.setActionEnabled(1, inProgress)");
    }

    @Test
    @DisplayName("ICF-UI-03: o resumo diz o que muda, o que não muda e o dinheiro envolvido")
    void icfUi03_summaryExplainsTheClose() {
        InventoryClosePreviewLineDTO rice = new InventoryClosePreviewLineDTO(1L, "ARR-5", "Arroz 5kg",
                new BigDecimal("10"), new BigDecimal("12"), new BigDecimal("2"), new BigDecimal("200"));
        InventoryClosePreviewDTO preview = new InventoryClosePreviewDTO(9L, "INV-2026/4", 3L, "Loja Central",
                2, 1, 5, new BigDecimal("200"), new BigDecimal("50"), new BigDecimal("150"), List.of(rice));

        assertThat(PhysicalInventoryCloseSummary.summaryLines(preview)).containsExactly(
                "Armazém: Loja Central",
                "Artigos contados: 2",
                "Artigos a acertar: 1",
                "Artigos não contados: 5 (não serão alterados)",
                "Sobras: " + PhysicalInventoryFormat.money(new BigDecimal("200")),
                "Faltas: " + PhysicalInventoryFormat.money(new BigDecimal("50")),
                "Variação líquida: " + PhysicalInventoryFormat.signedMoney(new BigDecimal("150")));
        Object[] row = PhysicalInventoryCloseSummary.row(rice);
        assertThat(row).hasSize(PhysicalInventoryCloseSummary.COLUMNS.length);
        assertThat(row[0]).isEqualTo("ARR-5");
        assertThat(row[4]).isEqualTo(PhysicalInventoryFormat.signedQuantity(new BigDecimal("2")));
    }

    @Test
    @DisplayName("ICF-UI-03: o Fecho & Acerto pede o resumo e só fecha depois de confirmar")
    void icfUi03_closeGoesThroughTheSummary() throws IOException {
        String coordinator = read("PhysicalInventoryOperationsCoordinator.java");
        int preview = coordinator.indexOf("apiClient.closePreview(currentSession.id())");
        int confirm = coordinator.indexOf("PhysicalInventoryCloseSummary.confirm(parent, preview)");
        int close = coordinator.indexOf("apiClient.closeAndAdjustStock(currentSession.id())");
        assertThat(preview).isPositive();
        assertThat(confirm).isGreaterThan(preview);
        assertThat(close).isGreaterThan(confirm);
        assertThat(read("PhysicalInventoryCloseSummary.java")).contains("\"Fechar e Acertar\"");
    }

    private static String read(String file) throws IOException {
        return Files.readString(INVENTORY.resolve(file));
    }

    private static WarehouseDTO warehouse(Long id, String name, boolean active) {
        return new WarehouseDTO(id, name, null, null, null, 1L, null, true, null, null, active);
    }
}
