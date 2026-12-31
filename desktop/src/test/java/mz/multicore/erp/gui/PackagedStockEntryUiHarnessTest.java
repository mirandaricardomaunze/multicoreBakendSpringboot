package mz.multicore.erp.gui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CX-UI-02 (docs/CADASTRO_POR_CAIXAS_SPEC.md §6): the desktop stock-in screens use PackagingEntryPanel and the entry by
 * boxes, so the server works out and checks the total; no screen redoes the sum of boxes by itself.
 */
@DisplayName("Harness da entrada por caixas no desktop (CX-UI-02)")
class PackagedStockEntryUiHarnessTest {

    private static final Path GUI = Path.of("src/main/java/mz/multicore/erp/gui");
    /** Each stock-in screen and the call that sends its boxes to the server. */
    private static final Map<String, String> ENTRIES = Map.of(
            "StockBatchEntryDialog.java", "registerPackagedEntry(");

    @Test
    @DisplayName("CX-UI-02: cada entrada de stock usa PackagingEntryPanel e envia as caixas ao servidor")
    void stockEntriesUseThePanelAndTheServer() throws Exception {
        for (Map.Entry<String, String> entry : ENTRIES.entrySet()) {
            String source = Files.readString(GUI.resolve(entry.getKey()));
            assertThat(source).as(entry.getKey()).contains("new PackagingEntryPanel()").contains(entry.getValue())
                    .doesNotContainPattern("\\* ?unitsPerBox|unitsPerBox ?\\*");
        }
    }

    /** Sales, purchases and transfers read the card through ProductPackaging, never by multiplying the card's fields. */
    private static final java.util.List<String> CARD_READERS = java.util.List.of(
            "PurchaseOrdersPanel.java", "PurchaseMetadataCoordinator.java", "StockTransferEditorRowCalculator.java",
            "StockTransferCreateModalDialog.java", "StockTransferReplenishmentHelper.java",
            "commercial/QuotationEditorForm.java", "commercial/QuotationEditorRowCalculator.java",
            "CommercialInvoiceDraftActions.java", "CommercialOrderEditorActions.java");

    @Test
    @DisplayName("CX-UI-02: vendas, compras e transferências lêem a composição da ficha num só sítio (ProductPackaging)")
    void purchasesAndTransfersReadTheCardInOnePlace() throws Exception {
        for (String file : CARD_READERS) {
            String source = Files.readString(GUI.resolve(file));
            assertThat(source).as(file).containsPattern("ProductPackaging\\.of|setCard\\(")
                    .doesNotContainPattern("packagesPerBox\\(\\)\\)? ?\\*|setUnitsPerBox\\(");
        }
        assertThat(Files.readString(GUI.resolve("PurchaseOrderReceivingDialog.java")))
                .contains("new PackagingQuantityRenderer(", "PackagingQuantityDialog.ask(", "COL_DAMAGED, COL_MISSING");
        assertThat(Files.readString(GUI.resolve("StockTransferEditorGridConfigurator.java")))
                .as("transferências: caixas inteiras, leitura em caixas e «Em caixas»")
                .contains("new WholeNumberCellEditor(\"As caixas\")", "new WholeNumberCellEditor(\"As embalagens\")",
                        "new PackagingQuantityRenderer(", "StockTransferBoxesAction.button(");
        assertThat(Files.readString(GUI.resolve("StockTransferBoxesAction.java"))).contains("PackagingQuantityDialog.ask(");
        assertThat(Files.readString(GUI.resolve("StockTransferCreateModalDialog.java"))).contains("StockTransferBoxesAction.button(");
        assertThat(Files.readString(GUI.resolve("commercial/SiteReturnForm.java"))).contains("PackagingBreakdown.of(");
    }
}
